package com.winlator

import android.app.Application
import android.util.Log
import androidx.preference.PreferenceManager
import com.tencent.mmkv.MMKV

class WinlatorApplication : Application() {
    companion object {
        private const val TAG = "WinlatorApplication"
        private const val MIGRATION_FLAG_KEY = "__mmkv_migrated_v1"
    }

    override fun onCreate() {
        super.onCreate()
        MMKV.initialize(this)
        MMKV.defaultMMKV(MMKV.MULTI_PROCESS_MODE, null)
        migrateLegacyPreferences()
    }

    @Suppress("UNCHECKED_CAST")
    private fun migrateLegacyPreferences() {
        val mmkv = MMKV.defaultMMKV()
        if (mmkv.decodeBool(MIGRATION_FLAG_KEY, false)) return
        try {
            val legacy = PreferenceManager.getDefaultSharedPreferences(this)
            for ((key, value) in legacy.all) {
                when (value) {
                    is String -> mmkv.encode(key, value)
                    is Int -> mmkv.encode(key, value)
                    is Long -> mmkv.encode(key, value)
                    is Boolean -> mmkv.encode(key, value)
                    is Float -> mmkv.encode(key, value)
                    is Set<*> -> mmkv.encode(key, value as Set<String>)
                }
            }
        }
        catch (e: Exception) {
            Log.e(TAG, "Failed to migrate legacy preferences", e)
        }
        mmkv.encode(MIGRATION_FLAG_KEY, true)
    }
}