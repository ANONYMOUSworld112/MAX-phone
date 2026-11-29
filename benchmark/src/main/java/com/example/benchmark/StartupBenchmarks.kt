package com.example.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import com.example.benchmark.BaselineProfileGenerator.Companion.PACKAGE_NAME
import com.example.benchmark.BaselineProfileGenerator.Companion.completeOnboardingIfVisible
import com.example.benchmark.BaselineProfileGenerator.Companion.navigateCoreDestinations
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmarks verifying cold startup timing (`timeToInitialDisplayMs`, `timeToFullDisplayMs`)
 * and navigation frame timing (`frameDurationCpuMs`, `frameOverrunMs`) with and without Baseline Profiles.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class StartupBenchmarks {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupCompilationNone() =
        benchmarkStartupAndNavigation(CompilationMode.None())

    @Test
    fun startupCompilationBaselineProfiles() =
        benchmarkStartupAndNavigation(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun benchmarkStartupAndNavigation(compilationMode: CompilationMode) {
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(StartupTimingMetric(), FrameTimingMetric()),
            compilationMode = compilationMode,
            startupMode = StartupMode.COLD,
            iterations = 5,
            setupBlock = {
                pressHome()
            }
        ) {
            startActivityAndWait()
            completeOnboardingIfVisible()
            navigateCoreDestinations()
        }
    }
}
