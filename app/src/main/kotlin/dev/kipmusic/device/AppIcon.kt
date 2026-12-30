package dev.kipmusic.device

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import dev.kipmusic.data.IconLook
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The icon of the app on the phone. Each look has an entry of its own in the manifest and only one of them is switched on.
 * The phone remembers which, so nothing is stored here.
 */
class AppIcon(private val context: Context) {
    private val phone = context.packageManager
    private val chosen = MutableStateFlow(shown().firstOrNull() ?: IconLook())

    val look: StateFlow<IconLook> = chosen.asStateFlow()

    /** Seen in the app at once. The phone gets it with [apply]. */
    fun choose(look: IconLook) { chosen.value = look }

    /** Some phones close an app while its icon changes, so this is done when the app is left. */
    fun apply() {
        val wanted = chosen.value
        val shown = shown()
        if (shown == listOf(wanted)) return
        // The new one comes first, the app is never without an icon.
        val changes = listOf(wanted to PackageManager.COMPONENT_ENABLED_STATE_ENABLED) + (shown - wanted).map { it to PackageManager.COMPONENT_ENABLED_STATE_DISABLED }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            phone.setComponentEnabledSettings(changes.map { (look, state) -> PackageManager.ComponentEnabledSetting(door(look), state, PackageManager.DONT_KILL_APP) })
        } else for ((look, state) in changes) phone.setComponentEnabledSetting(door(look), state, PackageManager.DONT_KILL_APP)
    }

    private fun door(look: IconLook) = ComponentName(context, look.door)

    /** What the phone lists now. After a change that was cut off it may be more than one. */
    private fun shown(): List<IconLook> {
        val open = phone.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName), 0).map { it.activityInfo.name }
        return IconLook.All.filter { it.door in open }
    }
}
