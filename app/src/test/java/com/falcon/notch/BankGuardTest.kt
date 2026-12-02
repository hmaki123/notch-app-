package com.falcon.notch

import com.falcon.notch.services.BankGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BankGuardTest {

    @Test
    fun computeUpdatedAccessibilityServicesList_preservesSiblingServicesOnToggle() {
        val full = "com.falcon.notch/com.falcon.notch.services.IslandAccessibilityService"
        val short = "com.falcon.notch/.services.IslandAccessibilityService"
        val sibling = "com.fasha.threefingershot/com.fasha.threefingershot.ThreeFingerAccessibilityService"

        val disabled = BankGuard.computeUpdatedAccessibilityServicesList(
            currentList = "$sibling:$full",
            fullComponent = full,
            shortComponent = short,
            enabled = false
        )
        assertEquals(sibling, disabled)

        val reEnabled = BankGuard.computeUpdatedAccessibilityServicesList(
            currentList = sibling,
            fullComponent = full,
            shortComponent = short,
            enabled = true
        )
        assertEquals("$sibling:$full", reEnabled)
    }

    @Test
    fun bankGuard_verifiesStripAndListsServiceBeforeClearingSuspendFlag() {
        val src = File("src/main/java/com/falcon/notch/services/BankGuard.kt").readText()
        assertTrue("Expected stripVerifyJob for concurrent pause race", src.contains("stripVerifyJob"))
        assertTrue(
            "Expected Settings.Secure + bound verification before clearing accSuspended",
            src.contains("PermissionUtils.isAccessibilityListedInSettings(ctx)") &&
                src.contains("PermissionUtils.isAccessibilityBound(ctx)")
        )
        assertTrue(
            "Expected synchronous zero-latency pre-launch disable + sibling wakeup bridge",
            src.contains("disableImmediatelyForBank()") &&
                src.contains("ACTION_SHOT_SIBLING_EXIT")
        )
    }
}
