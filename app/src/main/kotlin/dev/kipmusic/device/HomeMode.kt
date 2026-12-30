package dev.kipmusic.device

import android.app.KeyguardManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import dev.kipmusic.data.Features
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * kipmusic as the home screen of the phone. The phone itself remembers the choice and may take it back at any time,
 * so nothing is stored here and [refresh] reads it again at every return to the app.
 */
class HomeMode(private val context: Context) {
    private val roles = context.getSystemService(RoleManager::class.java)
    private val guard = context.getSystemService(KeyguardManager::class.java)
    private val door = ComponentName(context, "dev.kipmusic.HomeDoor")
    private val mode = MutableStateFlow(open && held)
    private val lock = MutableStateFlow(false)
    private var asking = false

    /** The home key of the phone leads to kipmusic. */
    val on: StateFlow<Boolean> = mode.asStateFlow()

    /** The app is seen over the lock screen and whoever holds the phone has not unlocked it. */
    val locked: StateFlow<Boolean> = lock.asStateFlow()

    private var open: Boolean
        get() = context.packageManager.getComponentEnabledSetting(door) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        set(value) = context.packageManager.setComponentEnabledSetting(
            door, if (value) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP,
        )
    private val held get() = roles.isRoleHeld(RoleManager.ROLE_HOME)

    init {
        // An earlier version may have left kipmusic as the home screen. The phone goes back to another one.
        if (!Features.phoneLook && open) leave()
    }

    /** The question of the phone whether kipmusic may be its home screen, `null` when the phone does not know such a choice. */
    fun ask(): Intent? {
        if (!Features.phoneLook || !roles.isRoleAvailable(RoleManager.ROLE_HOME)) return null
        // The phone only offers apps that have a home screen.
        open = true
        asking = true
        return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
    }

    /** The question was answered. */
    fun answered() {
        asking = false
        refresh()
    }

    /** kipmusic is an app like the others again, the phone goes back to another home screen. */
    fun leave() {
        asking = false
        open = false
        refresh()
    }

    fun refresh() {
        // Another home screen was chosen in the settings of the phone.
        if (open && !held && !asking) open = false
        mode.value = open && held
        lock.value = mode.value && guard.isDeviceLocked
    }

    companion object {
        /** What the home key of the phone starts. */
        fun door(): Intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
