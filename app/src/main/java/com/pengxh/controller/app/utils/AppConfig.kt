package com.pengxh.controller.app.utils

import android.content.Context
import androidx.core.content.edit

/**
 * 通用持久化入口：只负责 SharedPreferences 读写，不感知业务语义。
 * 业务 key 统一登记在 [Constant]，读写对称由调用方保证。
 */
object AppConfig {

    private const val PREF_NAME = "task_controller"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun contains(context: Context, key: String): Boolean = prefs(context).contains(key)

    fun loadString(context: Context, key: String, def: String = ""): String =
        prefs(context).getString(key, def) ?: def

    fun saveString(context: Context, key: String, value: String) =
        prefs(context).edit { putString(key, value) }

    fun loadInt(context: Context, key: String, def: Int = 0): Int =
        prefs(context).getInt(key, def)

    fun saveInt(context: Context, key: String, value: Int) =
        prefs(context).edit { putInt(key, value) }

    fun loadBoolean(context: Context, key: String, def: Boolean = false): Boolean =
        prefs(context).getBoolean(key, def)

    fun saveBoolean(context: Context, key: String, value: Boolean) =
        prefs(context).edit { putBoolean(key, value) }

    fun loadLong(context: Context, key: String, def: Long = 0L): Long =
        prefs(context).getLong(key, def)

    fun saveLong(context: Context, key: String, value: Long) =
        prefs(context).edit { putLong(key, value) }

    fun loadFloat(context: Context, key: String, def: Float = 0f): Float =
        prefs(context).getFloat(key, def)

    fun saveFloat(context: Context, key: String, value: Float) =
        prefs(context).edit { putFloat(key, value) }
}
