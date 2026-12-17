package com.pengxh.controller.app.model

data class CommandRecord(
    val cmdId: String,
    val cmd: String,
    var state: String,
    var reply: String = "",
    val ts: Long,
    var imageMsgId: String? = null
)
