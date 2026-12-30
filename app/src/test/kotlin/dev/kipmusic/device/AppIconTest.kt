package dev.kipmusic.device

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.AdaptiveIconDrawable
import dev.kipmusic.KipActivity
import dev.kipmusic.data.IconBack
import dev.kipmusic.data.IconLook
import dev.kipmusic.data.IconShoe
import dev.kipmusic.testContext
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The icon of the app in the phone's list of apps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppIconTest {
    private val pm = testContext.packageManager
    private val pink = IconLook(IconShoe.Pink, IconBack.Teal)

    /** What the phone lists for the app. */
    private fun doors() = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(testContext.packageName), 0).map { it.activityInfo }

    @Test
    fun `an update leaves the icon where it was`() {
        // The home screen of the phone knows the icon by this name since the first version.
        assertEquals(listOf("dev.kipmusic.MainActivity"), doors().map { it.name })
        assertEquals(IconLook(), AppIcon(testContext).look.value)
    }

    @Test
    fun `a chosen icon takes the place of the old one when the app is left`() {
        val icon = AppIcon(testContext)
        icon.choose(pink)
        assertEquals(pink, icon.look.value)
        assertEquals(listOf("dev.kipmusic.MainActivity"), doors().map { it.name })
        icon.apply()
        assertEquals(listOf(pink.door), doors().map { it.name })
        assertEquals(pink, AppIcon(testContext).look.value)
        icon.choose(IconLook())
        icon.apply()
        assertEquals(listOf("dev.kipmusic.MainActivity"), doors().map { it.name })
    }

    @Test
    @Config(sdk = [29])
    fun `it also works on the oldest phone`() = `a chosen icon takes the place of the old one when the app is left`()

    @Test
    fun `two icons left by an interrupted change become one`() {
        pm.setComponentEnabledSetting(ComponentName(testContext, pink.door), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        assertEquals(2, doors().size)
        AppIcon(testContext).apply()
        assertEquals(1, doors().size)
    }

    @Test
    fun `there is an icon for every pair of colours and it opens the app`() {
        val all = IconShoe.entries.flatMap { shoe -> IconBack.entries.map { IconLook(shoe, it) } }
        assertEquals(96, all.map { it.door }.toSet().size)
        for (look in all) {
            val info = assertNotNull(pm.getActivityInfo(ComponentName(testContext, look.door), PackageManager.MATCH_DISABLED_COMPONENTS), look.door)
            assertEquals(KipActivity::class.java.name, info.targetActivity)
            assertEquals(if (look == IconLook()) "ic_launcher" else "icon_${look.shoe}_${look.back}".lowercase(), testContext.resources.getResourceEntryName(info.iconResource))
            val icon = info.loadIcon(pm) as AdaptiveIconDrawable
            assertNotNull(icon.monochrome)
            assertTrue(icon.foreground != null && icon.background != null)
        }
    }
}
