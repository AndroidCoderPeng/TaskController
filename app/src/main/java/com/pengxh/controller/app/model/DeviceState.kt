package com.pengxh.controller.app.model

data class DeviceState(
    val online: Boolean,
    val execId: String,
    val model: String,
    val taskRunning: Boolean,
    val notifListener: Boolean,
    val projection: Boolean,
    val battery: Int,
    val endpoint: String,
    val ts: Long
)
