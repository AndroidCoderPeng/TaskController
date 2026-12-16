package com.pengxh.controller.app.utils

object Constant {
    const val CHINA_ZONE_ID = "Asia/Shanghai" // 日历分类统一时区（与节假日数据源对齐）

    // ============================================================
    // SharedPreferences 键
    // ============================================================
    const val MQTT_ROOM_ID_KEY = "MQTT_ROOM_ID_KEY"   // 配对房间 ID
    const val MQTT_PSK_KEY = "MQTT_PSK_KEY"           // 通道密钥
    const val MQTT_EXEC_ID_KEY = "MQTT_EXEC_ID_KEY"   // 受控端设备 ID（execId）
    const val MQTT_BROKER_KEY = "MQTT_BROKER_KEY"     // Broker URI（含协议与端口）
    const val MQTT_USERNAME_KEY = "MQTT_USERNAME_KEY" // Broker 认证用户名，空 = 无认证
    const val MQTT_PASSWORD_KEY = "MQTT_PASSWORD_KEY" // Broker 认证密码
    const val MQTT_COUNTER_KEY = "MQTT_COUNTER_KEY" // 发送计数器，同步落盘防 nonce 复用
    const val MQTT_CTL_ID_KEY = "MQTT_CTL_ID_KEY"   // 本端标识，clientId/from 派生用，首次生成
    const val MQTT_HISTORY_KEY = "MQTT_HISTORY_KEY" // 命令历史 JSON 数组

    // ============================================================
    // 发送策略配置
    // ============================================================
    const val AUTO_RETRY_ENABLED_KEY = "AUTO_RETRY_ENABLED_KEY" // 自动重发开关
    const val COMMAND_TIMEOUT_KEY = "COMMAND_TIMEOUT_KEY"       // 终态超时（秒）
}
