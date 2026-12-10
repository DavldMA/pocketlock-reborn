package pl.iskri.pocketlock

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

enum class Permission(val titleRes: Int, val descriptionRes: Int, val required: Boolean) {
    OVERLAY(R.string.status_overlay, R.string.wizard_overlay_text, true),
    USAGE(R.string.status_usage_access, R.string.wizard_usage_text, false),
    NOTIFICATIONS(R.string.status_notifications, R.string.wizard_notifications_text, false),
    BATTERY(R.string.status_battery, R.string.wizard_battery_text, false),
    ADMIN(R.string.status_device_admin, R.string.wizard_admin_text, false);

    fun isGranted(context: Context): Boolean = when (this) {
        OVERLAY -> Settings.canDrawOverlays(context)
        USAGE -> {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                context.applicationInfo.uid,
                context.packageName
            ) == AppOpsManager.MODE_ALLOWED
        }
        NOTIFICATIONS -> Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        BATTERY -> (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(context.packageName)
        ADMIN -> ScreenTimeout.isAdminActive(context)
    }

    fun actionLabel(context: Context): Int = when {
        !isGranted(context) -> R.string.btn_grant
        this == ADMIN -> R.string.btn_turn_off
        else -> R.string.btn_manage
    }

    fun open(activity: Activity) {
        if (!isGranted(activity)) return request(activity)
        when (this) {
            OVERLAY, USAGE -> request(activity)
            NOTIFICATIONS -> open(activity, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName))
            BATTERY -> open(activity, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            ADMIN -> (activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager)
                .removeActiveAdmin(ComponentName(activity, LockDeviceAdminReceiver::class.java))
        }
    }

    private fun request(activity: Activity) {
        val pkg = Uri.parse("package:${activity.packageName}")
        when (this) {
            OVERLAY -> open(activity, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg),
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            USAGE -> open(activity, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
            BATTERY -> open(activity, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            ADMIN -> open(activity, Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(
                    DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                    ComponentName(activity, LockDeviceAdminReceiver::class.java)
                )
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    activity.getString(R.string.device_admin_explanation)
                )
            })
        }
    }

    private fun open(activity: Activity, intent: Intent, fallback: Intent? = null) {
        try {
            activity.startActivity(intent)
        } catch (_: Exception) {
            fallback?.let { runCatching { activity.startActivity(it) } }
        }
    }

    companion object {
        fun missingRequired(context: Context): Boolean =
            entries.any { it.required && !it.isGranted(context) }
    }
}

object SystemScreenLock {
    enum class State(val textRes: Int, val color: Int) {
        NONE(R.string.screen_lock_ok, 0xFF7CE38B.toInt()),
        SWIPE(R.string.screen_lock_swipe, 0xFFFFB74D.toInt()),
        SECURE(R.string.screen_lock_secure, 0xFFFFB74D.toInt()),
        UNKNOWN(R.string.screen_lock_unknown, 0xFFAAAAAA.toInt())
    }

    // Android has no public API telling "None" from others, so this relies on what LockService saw on the last wake
    fun state(context: Context): State {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (km.isDeviceSecure) return State.SECURE
        val seen = Prefs.systemKeyguardSeen(context) ?: return State.UNKNOWN
        return if (seen) State.SWIPE else State.NONE
    }

    fun open(activity: Activity) {
        Prefs.clearSystemKeyguardSeen(activity)
        try {
            activity.startActivity(Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD))
        } catch (_: Exception) {
            runCatching { activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
        }
    }
}
