package me.yoganata.ritsu

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Keeps the launcher alias in step with Ura. Call sync() from every trigger in
 * spec/contract.md section 8, and fail open when a check cannot be read.
 *
 * The managed flag is a latch: the installer field follows the most recent
 * install, so a manual update would otherwise turn the module standalone.
 */
object ModuleVisibility {
    private const val URA_PACKAGE = "me.yoganata.ura"
    private const val LAUNCHER_ALIAS = "me.yoganata.ritsu.Launcher"
    private const val PREFS = "ura-module"
    private const val KEY_MANAGED = "managed"

    fun sync(context: Context) {
        val visible = !(isManaged(context) && isUraInstalled(context))
        val state = if (visible) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context.packageName, LAUNCHER_ALIAS),
            state,
            PackageManager.DONT_KILL_APP,
        )
    }

    private fun isManaged(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MANAGED, false)) return true
        if (!installedByUra(context)) return false
        prefs.edit().putBoolean(KEY_MANAGED, true).apply()
        return true
    }

    private fun installedByUra(context: Context): Boolean {
        val pm = context.packageManager
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(context.packageName)
        }
        return installer == URA_PACKAGE
    }

    private fun isUraInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(URA_PACKAGE, 0) }.isSuccess
}
