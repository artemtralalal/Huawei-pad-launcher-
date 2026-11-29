package com.magic.os.launcher.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("magic_os_launcher", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(v) = sp.edit().putBoolean("onboarding_done", v).apply()

    var displayScale: Float
        get() = sp.getFloat("display_scale", 0.85f)
        set(v) = sp.edit().putFloat("display_scale", v).apply()

    var refreshRate: Int
        get() = sp.getInt("refresh_rate", 120)
        set(v) = sp.edit().putInt("refresh_rate", v).apply()

    var desktopApps: Set<String>
        get() = sp.getStringSet("desktop_apps", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("desktop_apps", v).apply()

    var dockApps: List<String>
        get() = (sp.getString("dock_apps", "") ?: "").split("|").filter { it.isNotBlank() }
        set(v) = sp.edit().putString("dock_apps", v.joinToString("|")).apply()

    var wallpaperUri: String?
        get() = sp.getString("wallpaper_uri", null)
        set(v) = sp.edit().putString("wallpaper_uri", v).apply()

    var openAnimSpeed: Float
        get() = sp.getFloat("open_anim_speed", 1f)
        set(v) = sp.edit().putFloat("open_anim_speed", v).apply()

    var closeAnimSpeed: Float
        get() = sp.getFloat("close_anim_speed", 1f)
        set(v) = sp.edit().putFloat("close_anim_speed", v).apply()

    var closeBounce: Float
        get() = sp.getFloat("close_bounce", 0.18f)
        set(v) = sp.edit().putFloat("close_bounce", v).apply()

    var windowTilt: Boolean
        get() = sp.getBoolean("window_tilt", false)
        set(v) = sp.edit().putBoolean("window_tilt", v).apply()

    var closeArc: Float
        get() = sp.getFloat("close_arc", 0.10f)
        set(v) = sp.edit().putFloat("close_arc", v).apply()

    var iconOffsetX: Float
        get() = sp.getFloat("icon_offset_x", 0f)
        set(v) = sp.edit().putFloat("icon_offset_x", v).apply()

    var iconOffsetY: Float
        get() = sp.getFloat("icon_offset_y", 0f)
        set(v) = sp.edit().putFloat("icon_offset_y", v).apply()

    var iconPack: String?
        get() = sp.getString("icon_pack", null)
        set(v) = sp.edit().putString("icon_pack", v).apply()
}
