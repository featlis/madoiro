package jp.featlis.madoiro.data.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultHomeCheckerTest {

    @Test
    fun `returns default home true when resolved package matches release package`() {
        val status = DefaultHomeChecker.evaluateResolvedHome(
            selfPackageName = "jp.featlis.madoiro",
            resolvedPackageName = "jp.featlis.madoiro",
            resolvedActivityName = "jp.featlis.madoiro.MainActivity",
        )

        assertTrue(status.isDefaultHome)
        assertEquals("jp.featlis.madoiro", status.currentDefaultPackage)
        assertEquals("jp.featlis.madoiro.MainActivity", status.currentDefaultActivity)
    }

    @Test
    fun `returns default home true when resolved package matches debug package`() {
        val status = DefaultHomeChecker.evaluateResolvedHome(
            selfPackageName = "jp.featlis.madoiro.debug",
            resolvedPackageName = "jp.featlis.madoiro.debug",
            resolvedActivityName = "jp.featlis.madoiro.MainActivity",
        )

        assertTrue(status.isDefaultHome)
        assertEquals("jp.featlis.madoiro.debug", status.currentDefaultPackage)
    }

    @Test
    fun `returns default home false when resolved package is another launcher`() {
        val status = DefaultHomeChecker.evaluateResolvedHome(
            selfPackageName = "jp.featlis.madoiro.debug",
            resolvedPackageName = "com.google.android.apps.nexuslauncher",
            resolvedActivityName = "com.google.android.apps.nexuslauncher.NexusLauncherActivity",
        )

        assertFalse(status.isDefaultHome)
        assertEquals("com.google.android.apps.nexuslauncher", status.currentDefaultPackage)
        assertEquals(
            "com.google.android.apps.nexuslauncher.NexusLauncherActivity",
            status.currentDefaultActivity,
        )
    }

    @Test
    fun `treats android resolver activity as not default home with null package`() {
        val status = DefaultHomeChecker.evaluateResolvedHome(
            selfPackageName = "jp.featlis.madoiro",
            resolvedPackageName = "android",
            resolvedActivityName = "com.android.internal.app.ResolverActivity",
        )

        assertFalse(status.isDefaultHome)
        assertNull(status.currentDefaultPackage)
        assertNull(status.currentDefaultActivity)
    }

    @Test
    fun `treats null and blank package as not default home`() {
        val nullStatus = DefaultHomeChecker.evaluateResolvedHome(
            selfPackageName = "jp.featlis.madoiro",
            resolvedPackageName = null,
            resolvedActivityName = null,
        )
        assertFalse(nullStatus.isDefaultHome)
        assertNull(nullStatus.currentDefaultPackage)
        assertNull(nullStatus.currentDefaultActivity)

        val blankStatus = DefaultHomeChecker.evaluateResolvedHome(
            selfPackageName = "jp.featlis.madoiro",
            resolvedPackageName = "   ",
            resolvedActivityName = "SomeActivity",
        )
        assertFalse(blankStatus.isDefaultHome)
        assertNull(blankStatus.currentDefaultPackage)
        assertNull(blankStatus.currentDefaultActivity)
    }

    @Test
    fun `treats held ROLE_HOME on API 29+ as default home even when PM resolve differs`() {
        val status = DefaultHomeChecker.evaluateResolvedHome(
            selfPackageName = "jp.featlis.madoiro",
            resolvedPackageName = "com.android.settings",
            resolvedActivityName = null,
            isHomeRoleHeld = true,
        )
        assertTrue(status.isDefaultHome)
    }
}
