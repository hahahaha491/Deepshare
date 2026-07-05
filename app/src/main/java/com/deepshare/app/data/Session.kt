package com.deepshare.app.data

import android.content.Context

/** Sesi login sederhana di SharedPreferences. */
class Session(context: Context) {
    private val prefs = context.getSharedPreferences("deepshare_session", Context.MODE_PRIVATE)

    var username: String?
        get() = prefs.getString("username", null)
        set(v) = prefs.edit().putString("username", v).apply()

    fun logout() = prefs.edit().clear().apply()

    // Penghitung iklan yang sudah "dihapus" sesuai paket
    fun adRemovedCountToday(): Int {
        resetIfNeeded()
        return prefs.getInt("ads_removed_day", 0)
    }

    fun adRemovedCountThisHour(): Int {
        resetIfNeeded()
        return prefs.getInt("ads_removed_hour", 0)
    }

    fun recordAdRemoved() {
        resetIfNeeded()
        prefs.edit()
            .putInt("ads_removed_day", prefs.getInt("ads_removed_day", 0) + 1)
            .putInt("ads_removed_hour", prefs.getInt("ads_removed_hour", 0) + 1)
            .apply()
    }

    private fun resetIfNeeded() {
        val now = System.currentTimeMillis()
        val dayStart = prefs.getLong("day_start", 0L)
        val hourStart = prefs.getLong("hour_start", 0L)
        val e = prefs.edit()
        if (now - dayStart > 24 * 3600_000L) {
            e.putLong("day_start", now).putInt("ads_removed_day", 0)
        }
        if (now - hourStart > 3600_000L) {
            e.putLong("hour_start", now).putInt("ads_removed_hour", 0)
        }
        e.apply()
    }
}
