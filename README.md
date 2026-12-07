# 小满 · 校园生活助手

一个面向大学生的一站式校园生活 Android 应用，基于 Kotlin + Jetpack Compose 构建。

## 功能

- **AI 助手**：通过聊天完成记账、记录饮食、调整课表、添加作业待办
- **课表管理**：支持教务系统登录自动解析课表，支持调休、窜课、补课、停课等课表调整
- **账本**：手动记账，支持导入微信 / 支付宝账单 CSV（自动去重、预览后导入）
- **饮食记录**：记录每日三餐
- **番茄钟**：锁屏专注模式 + 小窗计时模式
- **天气**：结合天气数据，由 AI 主动提醒带伞等
- **长期记忆**：本地结构化记忆库，沉淀用户偏好与习惯，让 AI「不失忆」
- **数据备份与恢复**

## 技术栈

- Kotlin / Jetpack Compose (Material 3)
- Room、DataStore、WorkManager
- OkHttp、kotlinx.serialization、Jsoup

## 构建

环境要求：JDK 17、Android SDK 34。

1. 在项目根目录创建 `local.properties`，写入本机 SDK 路径：
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
2. 使用 Android Studio 打开项目直接运行（未内置 Gradle Wrapper，Android Studio 会自动配置），或使用本机 Gradle 构建：
   ```bash
   gradle assembleDebug
   ```

> AI 相关功能需要在应用「设置」中自行填写 API 地址、模型名称和 Key，仓库中不包含任何密钥。

## 版本

当前版本：v1.4.1
