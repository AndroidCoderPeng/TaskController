package com.pengxh.controller.app.utils

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.pengxh.controller.app.model.CommandRecord

object CommandHistoryStore {
    private const val MAX = 1000
    private val gson = Gson()

    fun load(): MutableList<CommandRecord> {
        val json = AppConfig.loadString(Constant.MQTT_HISTORY_KEY)
        if (json.isEmpty()) return mutableListOf()
        return runCatching {
            gson.fromJson<MutableList<CommandRecord>>(
                json,
                object : TypeToken<MutableList<CommandRecord>>() {}.type
            )
        }.getOrNull() ?: mutableListOf()
    }

    fun add(record: CommandRecord) {
        val list = load()
        list.add(0, record)
        save(list.take(MAX))
    }

    fun delete(record: CommandRecord) {
        val list = load()
        list.removeAll { it.cmdId == record.cmdId }
        save(list)
    }

    fun update(cmdId: String, state: String, reply: String) {
        val list = load()
        val record = list.firstOrNull { it.cmdId == cmdId } ?: return
        record.state = state
        record.reply = reply
        save(list)
    }

    fun updateImage(cmdId: String, msgId: String) {
        val list = load()
        val record = list.firstOrNull { it.cmdId == cmdId } ?: return
        record.imageMsgId = msgId
        save(list)
    }

    fun clear() {
        AppConfig.saveString(Constant.MQTT_HISTORY_KEY, "")
    }

    private fun save(list: List<CommandRecord>) {
        AppConfig.saveString(Constant.MQTT_HISTORY_KEY, gson.toJson(list))
    }

    /**
     * 统计缓存文件大小，不是指缓存的条目数量
     * */
    fun cacheSize(): Int {
        val json = AppConfig.loadString(Constant.MQTT_HISTORY_KEY)
        return json.toByteArray().size
    }
}