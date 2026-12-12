package me.yoganata.ritsu

import android.app.Service
import android.content.Intent
import android.os.IBinder
import me.yoganata.ura.contract.IModule

/**
 * The only component Ura binds. Everything else in this file is a sketch:
 * store the values in the app's own settings and apply them on the next frame.
 */
class ModuleService : Service() {
    private val binder = object : IModule.Stub() {
        override fun setTheme(mode: Int) {
            // THEME_LIGHT or THEME_DARK. Ignore anything else.
        }

        override fun setLanguage(tag: String) {
            // BCP-47. "" means follow the system locale.
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder
}
