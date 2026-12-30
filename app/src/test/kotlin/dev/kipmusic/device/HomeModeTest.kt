package dev.kipmusic.device

import android.app.KeyguardManager
import android.app.role.RoleManager
import android.content.Intent
import dev.kipmusic.PhoneLook
import dev.kipmusic.data.Features
import dev.kipmusic.testContext
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowRoleManager
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeModeTest {
    @get:Rule
    val look = PhoneLook()

    private val roles: ShadowRoleManager = shadowOf(testContext.getSystemService(RoleManager::class.java))
    private val guard = shadowOf(testContext.getSystemService(KeyguardManager::class.java))
    private val homes get() = testContext.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).count { it.activityInfo.packageName == testContext.packageName }

    private fun turnOn() = HomeMode(testContext).also {
        roles.addAvailableRole(RoleManager.ROLE_HOME)
        assertNotNull(it.ask())
        roles.addHeldRole(RoleManager.ROLE_HOME)
        it.answered()
    }

    @Test
    fun `kipmusic is no home screen until it is asked for`() {
        assertEquals(0, homes)
        assertFalse(HomeMode(testContext).on.value)
        // A phone without this choice.
        assertNull(HomeMode(testContext).ask())
        assertEquals(0, homes)
    }

    @Test
    fun `the phone agrees and the mode is found again after a restart`() {
        assertTrue(turnOn().on.value)
        assertEquals(1, homes)
        assertTrue(HomeMode(testContext).on.value)
    }

    @Test
    fun `a refusal leaves nothing behind`() {
        roles.addAvailableRole(RoleManager.ROLE_HOME)
        val home = HomeMode(testContext)
        home.ask()
        // The question stands over the app, reading the state meanwhile does not take it back.
        home.refresh()
        assertEquals(1, homes)
        home.answered()
        assertFalse(home.on.value)
        assertEquals(0, homes)
    }

    @Test
    fun `the mode ends in the app or in the settings of the phone`() {
        val home = turnOn()
        home.leave()
        assertFalse(home.on.value)
        assertEquals(0, homes)

        val again = turnOn()
        roles.removeHeldRole(RoleManager.ROLE_HOME)
        again.refresh()
        assertFalse(again.on.value)
        assertEquals(0, homes)
    }

    @Test
    fun `only the home screen knows about the lock of the phone`() {
        val home = HomeMode(testContext)
        guard.setIsDeviceLocked(true)
        home.refresh()
        assertFalse(home.locked.value)
        val on = turnOn()
        assertTrue(on.locked.value)
        guard.setIsDeviceLocked(false)
        on.refresh()
        assertFalse(on.locked.value)
    }

    @Test
    fun `with the look of a phone switched off kipmusic leaves the home screen by itself`() {
        turnOn()
        Features.phoneLook = false
        val home = HomeMode(testContext)
        assertFalse(home.on.value)
        assertEquals(0, homes)
        assertNull(home.ask())
        assertEquals(0, homes)
    }
}
