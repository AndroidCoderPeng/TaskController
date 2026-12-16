package com.pengxh.controller.app.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * 通用持久化入口：只负责 SharedPreferences 读写，不感知业务语义。
 * 业务 key 统一登记在 [Constant]，读写对称由调用方保证。
 */
object AppConfig {

    private lateinit var sp: SharedPreferences

    fun initialize(context: Context) {
        sp = context.getSharedPreferences(
            context.packageName.substringAfterLast('.'), Context.MODE_PRIVATE
        )
    }

    fun contains(key: String): Boolean = sp.contains(key)

    fun loadString(key: String, def: String = ""): String = sp.getString(key, def) ?: def

    fun saveString(key: String, value: String) = sp.edit { putString(key, value) }

    fun loadInt(key: String, def: Int = 0): Int = sp.getInt(key, def)

    fun saveInt(key: String, value: Int) = sp.edit { putInt(key, value) }

    fun loadBoolean(key: String, def: Boolean = false): Boolean = sp.getBoolean(key, def)

    fun saveBoolean(key: String, value: Boolean) = sp.edit { putBoolean(key, value) }

    fun loadLong(key: String, def: Long = 0L): Long = sp.getLong(key, def)

    fun saveLong(key: String, value: Long) = sp.edit { putLong(key, value) }

    /**
     * 同步落盘写 Long。仅用于 nonce 计数器这类"丢失即安全事故"的值，
     * 普通配置不要用它（commit 阻塞主线程）。
     * */
    fun saveLongSync(key: String, value: Long) = sp.edit(true) { putLong(key, value) }

    fun loadFloat(key: String, def: Float = 0f): Float = sp.getFloat(key, def)

    fun saveFloat(key: String, value: Float) = sp.edit { putFloat(key, value) }
}
