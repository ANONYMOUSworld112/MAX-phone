package com.example.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import com.example.benchmark.BaselineProfileGenerator.Companion.PACKAGE_NAME
import com.example.benchmark.BaselineProfileGenerator.Companion.completeOnboardingIfVisible
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmarks measuring MAX-phone startup and initial Home rendering:
 * - Cold startup (`StartupMode.COLD`) without vs. with Baseline Profiles
 * - Warm startup (`StartupMode.WARM`) when the process remains alive
 * - Home screen rendering & initial list scrolling
 *
 * Captures `StartupTimingMetric`, `FrameTimingMetric`, and custom Perfetto `TraceSectionMetric`
 * sections (`MaxApp.applicationCreate`, `MaxApp.activityCreate`, `MaxApp.backgroundStartupIO`,
 * `MaxApp.backgroundWarmupIO`) plus `.perfetto-trace` files for every iteration.
 */
@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
@LargeTest
class StartupBenchmarks {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private fun startupMetrics() = listOf(
        StartupTimingMetric(),
        FrameTimingMetric(),
        TraceSectionMetric("MaxApp.applicationCreate"),
        TraceSectionMetric("MaxApp.activityCreate"),
        TraceSectionMetric("MaxApp.backgroundStartupIO"),
        TraceSectionMetric("MaxApp.backgroundWarmupIO")
    )

    @Test
    fun coldStartupCompilationNone() = measureStartup(
        compilationMode = CompilationMode.None(),
        startupMode = StartupMode.COLD
    )

    @Test
    fun coldStartupBaselineProfiles() = measureStartup(
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = StartupMode.COLD
    )

    @Test
    fun warmStartupBaselineProfiles() = measureStartup(
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = StartupMode.WARM
    )

    @Test
    fun homeRenderingBenchmark() {
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(
                StartupTimingMetric(),
                FrameTimingMetric(),
                TraceSectionMetric("MaxApp.activityCreate")
            ),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            startupMode = StartupMode.COLD,
            iterations = 5,
            setupBlock = {
                pressHome()
            }
        ) {
            startActivityAndWait()
            completeOnboardingIfVisible()

            val homeList = device.wait(
                Until.findObject(By.res("command_home_list")),
                3_500L
            )
            if (homeList != null) {
                homeList.setGestureMargin(device.displayWidth / 8)
                homeList.fling(Direction.DOWN)
                device.waitForIdle()
                homeList.fling(Direction.UP)
                device.waitForIdle()
            }
        }
    }

    private fun measureStartup(
        compilationMode: CompilationMode,
        startupMode: StartupMode
    ) {
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = startupMetrics(),
            compilationMode = compilationMode,
            startupMode = startupMode,
            iterations = 5,
            setupBlock = {
                pressHome()
            }
        ) {
            startActivityAndWait()
            completeOnboardingIfVisible()
            device.wait(Until.hasObject(By.res("command_home_list")), 3_500L)
        }
    }
}
