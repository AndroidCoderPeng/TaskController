package com.pengxh.controller.app.model

data class RemoteCmd(
    val cmd: String,
    val desc: String,
    var state: String = "待发送"
)
