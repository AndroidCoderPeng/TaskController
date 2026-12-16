package com.pengxh.controller.app.mqtt

import android.util.Log
import com.google.gson.JsonObject
import com.pengxh.controller.app.mqtt.protocol.CommandFrame
import com.pengxh.controller.app.mqtt.protocol.EventFrame
import com.pengxh.controller.app.utils.AppConfig
import com.pengxh.controller.app.utils.Constant
import java.util.UUID

/**
 * 会话层：把传输层给的明文 JSON 归类为回执 / 事件 / state 快照，交给上层。
 */
class MqttSession(private val listener: SessionListener) {

    private val kTag = "MqttSession"

    interface SessionListener {
        fun onReceipt(cmdId: String, state: String, text: String, image: JsonObject?)
        fun onEvent(frame: EventFrame)
        fun onStateSnapshot(json: JsonObject)
    }

    fun onMessage(json: JsonObject) {
        // 回执：带 re + state
        if (json.has("re") && json.has("state")) {
            val cmdId = json.get("re")?.asString ?: return
            val state = json.get("state")?.asString ?: return
            val text = json.get("text")?.asString ?: ""
            val image = json.get("image")?.takeIf {
                it.isJsonObject
            }?.asJsonObject
            listener.onReceipt(cmdId, state, text, image)
            return
        }

        // 事件帧：type == "event"
        if (json.get("type")?.takeIf { it.isJsonPrimitive }?.asString == EventFrame.TYPE_EVENT) {
            val frame = EventFrame.parse(json) ?: run {
                Log.w(kTag, "事件帧解析失败")
                return
            }
            listener.onEvent(frame)
            return
        }
        // 其余按 state 快照处理
        listener.onStateSnapshot(json)
    }

    // 构建指令信封明文（下发前调用，交给 MqttTransport.publish）
    fun buildCommand(cmd: String, args: JsonObject = JsonObject()): String {
        val from = "ctl-" + AppConfig.loadString(Constant.MQTT_CTL_ID_KEY)
        val to = "dt-" + AppConfig.loadString(Constant.MQTT_EXEC_ID_KEY)
        val cmdId = UUID.randomUUID().toString()
        val n = AppConfig.loadLong(Constant.MQTT_COUNTER_KEY, 0L) + 1
        return JsonObject().apply {
            addProperty("v", CommandFrame.CURRENT_VERSION)
            addProperty("from", from)
            addProperty("to", to)
            addProperty("cmdId", cmdId)
            addProperty("cmd", cmd)
            add("args", args)
            addProperty("ts", System.currentTimeMillis())
            addProperty("n", n)
        }.toString()
    }
}