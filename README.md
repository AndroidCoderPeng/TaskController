# TaskController

TaskController 是 DailyTask 的 MQTT 指令端 Android App。扫描受控端生成的配对二维码后，通过 MQTT Broker
向受控端下发远程指令，并接收命令回执、事件帧与设备状态快照。

## 角色与链路

- **受控端（DailyTask）**：7×24 常驻运行，负责生成配对二维码并持有通道凭据所有权。
- **指令端（本 App）**：扫码获取 Broker 地址、房间 ID 与密钥，按需下发指令。
- **Broker（BYO 模式）**：地址与认证凭据由二维码携带，App 不内置公共 Broker。

## 主要功能

### 扫码配对

- CameraX + ML Kit 识别二维码，仅接受 `v == 1 && role == "executor"`。
- 绑定后保存 `execId / roomId / psk / broker / username / password` 到
  SharedPreferences；重新绑定会替换当前凭证。

配对二维码字段：

| 字段                      | 说明                  |
|-------------------------|---------------------|
| `v`                     | 版本号，固定为 `1`         |
| `role`                  | 固定为 `executor`      |
| `execId`                | 受控端设备 ID            |
| `roomId`                | 配对房间 ID             |
| `broker`                | Broker URI（含协议与端口）  |
| `psk`                   | 通道密钥                |
| `username` / `password` | Broker 认证凭据，为空表示无认证 |

### 指令面板

支持以下 10 条命令，具体含义见 `CommandFragment`：

`CLOCK_IN`、`STATUS`、`START_TASK`、`STOP_TASK`、`RECYCLE_ON`、`RECYCLE_OFF`、`SCREEN_OFF`、`SCREEN_ON`、
`ATTENDANCE_LOG`、`SCREENSHOT`。

- 回执状态：`ACKED / RUNNING / SUCCESS / FAILED / UNSUPPORTED / DENIED`。
- 自动重发上限与终态超时由 `CommandPolicy` 定义；`CLOCK_IN` 不自动重试。
- 设置页可切换自动重发开关、调整终态超时、清除命令历史。

### 回执、事件与状态

- `MqttSession` 按 `re + state`、`type == "event"`、state 快照三类分流上行消息。
- 截图分片按 `msgId` 重组，支持大图查看。
- 设备状态快照展示电量等信息。

## 技术栈

| 项         | 版本 / 说明                                                                               |
|-----------|---------------------------------------------------------------------------------------|
| 语言        | Kotlin                                                                                |
| Gradle    | 8.13（腾讯镜像）                                                                            |
| AGP       | 8.11.1                                                                                |
| Kotlin 插件 | 2.3.20                                                                                |
| SDK       | minSdk 26 / targetSdk 36 / compileSdk 36                                              |
| Java      | 17                                                                                    |
| MQTT      | Eclipse Paho 1.2.5                                                                    |
| 扫码        | CameraX 1.5.1 + ML Kit barcode-scanning 17.2.0                                        |
| 其他        | Gson、Kotlin 协程、Material Components、SmartRefreshLayout、Glide、PhotoView、EasyPermissions |

## 目录结构

```text
app/src/main/java/com/pengxh/controller/app/
├── base/          Activity / Fragment 基类
├── mqtt/          MQTT 传输与会话层
│   ├── codec/     帧编解码、计数器、分片重组、加解密
│   └── protocol/  指令帧、事件帧、命令策略
├── fragment/      指令 / 回执 / 设置三个页面
├── view/          MainActivity、扫码页、大图页
├── adapter/       列表适配器
├── model/         数据模型
├── utils/         SharedPreferences 封装、常量、存储、通知
├── widgets/       自定义 View
└── extensions/    Kotlin 扩展
```

## 构建

环境要求：Android Studio、JDK 17、Android SDK Platform 36。

```bash
./gradlew assembleDebug
./gradlew assembleRelease
```

- APK 输出目录：`app/build/outputs/apk/<variant>/`
- 文件名格式：`TC_yyyyMMdd_<versionName>.apk`，如 `TC_20261218_2.5.2.1.apk`
- release 签名：密钥库 `app/TaskController.jks`，配置在 `app/build.gradle`
- JVM 单测：`./gradlew test`

## 权限

- 网络：`INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`
- 扫码：扫码流程中申请 `CAMERA` 与位置权限
- 通知：`POST_NOTIFICATIONS`，用于命令结果通知
