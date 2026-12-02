package com.safarsaathi.rides.m01

import android.content.Context

internal object RecoveryStore {
    private const val PREFS = "safarsaathi_recovery"
    private const val MODE = "last_mode"
    private const val MODE_UID = "last_mode_uid"
    private const val PENDING_LINK = "pending_protected_link"
    private const val PERMISSION_PREFIX = "asked_"

    fun driverMode(context: Context, uid: String?): Boolean {
        if (uid == null) return false
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return preferences.getString(MODE_UID, null) == uid &&
            preferences.getString(MODE, "passenger") == "driver"
    }

    fun saveMode(context: Context, uid: String?, driver: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(MODE_UID, uid)
            .putString(MODE, if (driver) "driver" else "passenger").apply()
    }

    fun pendingLink(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PENDING_LINK, null)

    fun savePendingLink(context: Context, raw: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(PENDING_LINK, raw).commit()
    }

    fun clearPendingLink(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(PENDING_LINK).apply()
    }

    fun permissionAsked(context: Context, purpose: PermissionPurpose): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(PERMISSION_PREFIX + purpose.name, false)

    fun markPermissionAsked(context: Context, purpose: PermissionPurpose) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(PERMISSION_PREFIX + purpose.name, true).apply()
    }
}
