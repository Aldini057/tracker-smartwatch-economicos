package com.tracker.smartwatch

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReplyStore {
    private const val PREFS_NAME = "tracker_reply_prefs"
    private const val KEY_LOG = "reply_log"

    fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun appendEntry(context: Context, sourceType: String, replyText: String) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val line = "[$timestamp] ($sourceType) → $replyText"
        val current = getLog(context)
        val updated = if (current.isBlank()) line else "$line\n$current"
        getPrefs(context).edit().putString(KEY_LOG, updated).apply()
    }

    fun getLog(context: Context): String {
        return getPrefs(context).getString(KEY_LOG, "").orEmpty()
    }

    fun clear(context: Context) {
        getPrefs(context).edit().remove(KEY_LOG).apply()
    }
}
