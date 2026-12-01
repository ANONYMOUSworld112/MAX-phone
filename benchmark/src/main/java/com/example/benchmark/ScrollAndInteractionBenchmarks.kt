package com.example.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import com.example.benchmark.BaselineProfileGenerator.Companion.PACKAGE_NAME
import com.example.benchmark.BaselineProfileGenerator.Companion.completeOnboardingIfVisible
import com.example.benchmark.BaselineProfileGenerator.Companion.navigateCoreDestinations
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmarks measuring frame timing (`frameDurationCpuMs`, `frameOverrunMs`) across MAX's
 * core interactive user journeys:
 * 1. Navigation across Home, Today, Tasks, Vault, and Tools
 * 2. Today screen vertical scrolling
 * 3. Tasks & Reminders list scrolling and tab switching
 * 4. Vault search input filtering & tab switching
 * 5. Live assistant UI responsiveness on the Home screen
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class ScrollAndInteractionBenchmarks {

    @get:Rule
    val rule = MacrobenchmarkRule()

    private val baselineProfileMode = CompilationMode.Partial(BaselineProfileMode.Require)

    @Test
    fun navigationAllDestinationsBenchmark() {
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = baselineProfileMode,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                completeOnboardingIfVisible()
            }
        ) {
            navigateCoreDestinations()
        }
    }

    @Test
    fun todayScrollingBenchmark() {
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = baselineProfileMode,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                completeOnboardingIfVisible()
                openDestination("nav_today", "Today")
            }
        ) {
            val todayList = device.wait(Until.findObject(By.res("today_overview_list")), 3_000L)
            if (todayList != null) {
                todayList.setGestureMargin(device.displayWidth / 8)
                repeat(2) {
                    todayList.fling(Direction.DOWN)
                    device.waitForIdle()
                    todayList.fling(Direction.UP)
                    device.waitForIdle()
                }
            }
        }
    }

    @Test
    fun tasksScrollingBenchmark() {
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = baselineProfileMode,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                completeOnboardingIfVisible()
                openDestination("nav_tasks", "Tasks")
            }
        ) {
            val tasksList = device.wait(Until.findObject(By.res("tasks_list")), 3_000L)
            if (tasksList != null) {
                tasksList.setGestureMargin(device.displayWidth / 8)
                tasksList.fling(Direction.DOWN)
                device.waitForIdle()
                tasksList.fling(Direction.UP)
                device.waitForIdle()
            }
            device.findObject(By.res("tab_reminders"))?.let {
                it.click()
                device.waitForIdle()
            }
            device.findObject(By.res("tab_tasks"))?.let {
                it.click()
                device.waitForIdle()
            }
        }
    }

    @Test
    fun vaultSearchBenchmark() {
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = baselineProfileMode,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                completeOnboardingIfVisible()
                openDestination("nav_vault", "Vault")
            }
        ) {
            val searchField = device.wait(Until.findObject(By.res("vault_search_input")), 3_000L)
            if (searchField != null) {
                searchField.click()
                searchField.text = "meeting"
                device.waitForIdle()
                searchField.text = "focus"
                device.waitForIdle()
                searchField.text = ""
                device.waitForIdle()
            }
            listOf("vault_tab_ideas", "vault_tab_notes", "vault_tab_memory").forEach { tag ->
                device.findObject(By.res(tag))?.let {
                    it.click()
                    device.waitForIdle()
                }
            }
        }
    }

    @Test
    fun liveAssistantUiBenchmark() {
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = baselineProfileMode,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                completeOnboardingIfVisible()
                device.wait(Until.hasObject(By.res("command_home_list")), 3_500L)
            }
        ) {
            // Exercise LIVE <-> CHAT mode switching and unified conversation scrolling
            device.findObject(By.res("interaction_mode_chat"))?.let {
                it.click()
                device.waitForIdle()
            }
            device.findObject(By.res("unified_chat_list"))?.let { chatList ->
                chatList.setGestureMargin(device.displayWidth / 8)
                chatList.fling(Direction.DOWN)
                device.waitForIdle()
            }
            device.findObject(By.res("interaction_mode_live"))?.let {
                it.click()
                device.waitForIdle()
            }
            device.findObject(By.res("toggle_text_composer_button"))?.let {
                it.click()
                device.waitForIdle()
                it.click()
                device.waitForIdle()
            }
            device.findObject(By.res("activity_monitor_card"))?.let { card ->
                card.setGestureMargin(device.displayWidth / 8)
                device.waitForIdle()
            }
        }
    }

    private fun MacrobenchmarkScope.openDestination(resTag: String, label: String) {
        val navItem = device.wait(Until.findObject(By.res(resTag)), 3_000L)
            ?: device.findObject(By.text(label))
        if (navItem != null) {
            navItem.click()
            device.waitForIdle()
        }
    }
}
