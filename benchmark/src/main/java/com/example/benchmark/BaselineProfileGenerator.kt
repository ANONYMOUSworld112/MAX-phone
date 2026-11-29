package com.example.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates Baseline Profiles and Startup Profiles for MAX-phone (`com.aistudio.maxcommand.kxrqvn`).
 *
 * Precompiles critical startup and navigation code paths:
 * 1. Application & MainActivity cold startup (`includeInStartupProfile = true`)
 * 2. Initial Onboarding / Local Guest fast-entry or Command Home rendering
 * 3. Primary navigation tabs: Home -> Today -> Tasks -> Vault -> Tools -> Home
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generateBaselineProfile() {
        rule.collect(
            packageName = PACKAGE_NAME,
            includeInStartupProfile = true,
            maxIterations = 15
        ) {
            pressHome()
            startActivityAndWait()

            // Exercise onboarding guest path if displayed on a fresh install
            completeOnboardingIfVisible()

            // Exercise primary navigation destinations to precompile Compose screens & state pipelines
            navigateCoreDestinations()
        }
    }

    companion object {
        const val PACKAGE_NAME = "com.aistudio.maxcommand.kxrqvn"
        private const val UI_WAIT_TIMEOUT_MS = 3_500L

        fun MacrobenchmarkScope.completeOnboardingIfVisible() {
            val guestButton = device.wait(
                Until.findObject(By.res("onboarding_guest_button")),
                1_500L
            ) ?: device.findObject(By.textContains("Continue Without Sign-In"))
            if (guestButton != null) {
                guestButton.click()
                device.waitForIdle()
            }
        }

        fun MacrobenchmarkScope.navigateCoreDestinations() {
            // Wait for Command Home screen to settle
            device.wait(Until.hasObject(By.res("command_home_list")), UI_WAIT_TIMEOUT_MS)

            val destinations = listOf(
                "nav_today" to "Today",
                "nav_tasks" to "Tasks",
                "nav_vault" to "Vault",
                "nav_tools" to "Tools",
                "nav_command" to "Home"
            )

            for ((resTag, labelText) in destinations) {
                val navItem = device.findObject(By.res(resTag))
                    ?: device.findObject(By.text(labelText))
                if (navItem != null) {
                    navItem.click()
                    device.waitForIdle()
                }
            }
        }
    }
}
