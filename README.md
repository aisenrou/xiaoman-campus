# 小满 · 校园生活助手

<p align="center">
  <b>把日子过满一点</b><br>
  一个本地优先、AI 陪伴的大学生活记录 App
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-1.9.24-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Room" src="https://img.shields.io/badge/Room-SQLite-3DDC84">
  <img alt="Version" src="https://img.shields.io/badge/version-1.6.0-orange">
  <img alt="Min SDK" src="https://img.shields.io/badge/minSdk-26-blue">
</p>

> 所有数据默认只保存在你的手机里。没有云端账号，没有自建服务器，AI 接口由你自己选择。

## 目录

- [下载](#下载)
- [项目简介](#项目简介)
- [功能特性](#功能特性)
- [界面结构](#界面结构)
- [技术架构](#技术架构)
- [技术栈](#技术栈)
- [项目结构](#项目结构)
- [构建与运行](#构建与运行)
- [AI 接口配置](#ai-接口配置)
- [数据与隐私](#数据与隐私)
- [常见问题](#常见问题)
- [参与贡献](#参与贡献)
- [免责声明](#免责声明)

## 下载

最新版本：**v1.6.0**，前往 [Releases](https://github.com/aisenrou/xiaoman-campus/releases/latest) 下载最新 APK。

> 安装包与历史版本使用相同签名，可直接覆盖安装，数据不会丢失。

## 项目简介

小满是一款面向大学生的 Android 应用，把课表、账本、饮食、手账、番茄钟、天气和 AI 陪伴放进同一个地方。它不追求大而全的功能堆砌，而是希望用最少的操作把日常记录完整地留下来，再让 AI 帮你把这些零散信息串起来。

设计原则：

- **本地优先**：账本、课表、记忆、聊天记录等全部存放在本机应用私有目录，应用没有自建云端服务。
- **AI 可插拔**：兼容 OpenAI 格式的任意接口，API Key 只保存在本机设置中。
- **自动去重**：微信 / 支付宝账单导入、课表导入都会先解析、去重并预览，确认后才写入。
- **自然语言即操作**：记账、记饮食、改课表、加待办都可以直接用聊天完成。

## 功能特性

### 小满 AI

- **首次安装分步引导**：第一次打开会一步步问名字、身体档案、城市、课表、AI 接口、是否开启识图、记忆档位和 MAX 模式，不强制使用 AI，并内置 DeepSeek 注册、充值、创建 API Key 教程。
- **对话式操作数据**：说“午饭 25 块”就能记账，说“周三下午加一节高数”就能调整课表，也能记录饮食、添加待办。
- **兼容 OpenAI 格式接口**：接口地址、模型、温度、最大回复 token 均可自定义。
- **主动消息**：按设定间隔主动找你说话，可结合天气、课表与待办生成内容。
- **AI 速记**：把一段自然语言拆解为账本、饮食、待办等结构化记录。
- **长期记忆**：本地结构化记忆库，从聊天与记录中提炼偏好和习惯，跨会话调用，让 AI「不失忆」。
- **小满日记**：AI 以陪伴者视角生成日记，可由后台任务定时生成，并展示在首页。
- **识图（可选）**：可单独配置识图接口，关闭后聊天页不显示图片上传入口；支持拍食物估算份量与维生素、账单图片识别，也可以直接发课表截图导入当前一周的课程。
- **通知自动记账（可选）**：用户主动授权通知读取后，从微信/支付宝等支付通知里提取金额，先进入待确认列表，不直接写入，避免和聊天记账重复。
- **最大回复 token**：100-7000 可调，温度同样可调。

### 课表

- **教务系统登录导入**：内置 WebView 登录教务系统，自动解析课程、教室、老师、时间等字段；本地规则认不出来时，可用已配置的 AI 接口兜底识别页面。
- **课表调整**：支持调休、窜课、补课、停课。
- **周次视图**：按周查看课程，首页展示今日课程。
- **上课提醒**：基于 WorkManager 的课程提醒通知。
- **节次时间自定义**：每天 6~16 节可调，逐节修改起止时间，并可开启早自习、午休、晚自习时段。
- **左右滑动换周**：在课表上左右滑动切换上一周/下一周。
- **导入后核对**：逐门确认老师、教室、星期和节次，缺字段会标出。

### 账本

- 日常收支记录与一级/二级分类统计。
- **微信 / 支付宝 / 第三方账单导入**：新版微信默认导出的 XLSX 可直接导入，同时兼容 CSV、TSV 和其他记账 App 导出的表格，有没有表头都能识别，自动判断时间、金额、收支和分类列，去重后预览确认再写入账本。
- **账单图片识别**：在聊天里发账单图片，小满识图后整理成待确认记账动作。
- **通知自动记账**：读取支付通知并显示来源应用名，可选择先审核或直接入账；默认关闭，准确率有限，可能和聊天记账重复。
- **人情账本 / AA**：记录随礼、收礼、AA 分账，不影响普通账本支出。

### 饮食与身体

- 三餐、夜宵、奶茶记录，本地食物库约 2400+ 条（含品牌与估算扩充库）。
- 身体档案：身高、体重、年龄、活动量，个性化计算热量、蛋白质、碳水、脂肪和矿物质/维生素目标。
- 随手拍食物：识图估算食物、份量、热量和微量营养，生成待确认饮食记录。
- AI 速记可直接生成饮食记录；日记和作业支持图片。

### 健康数据（实验，已隐藏）

- 通过 Android [Health Connect](https://developer.android.com/health-and-fitness/guides/health-connect) 读取步数、距离、活动消耗、睡眠、心率、血氧和呼吸频率。
- 目前多数小米/华为机型没有 Health Connect 入口，该功能暂时无法正常使用，已隐藏到「设置 → 高级 → 开发者模式」里，普通用户不会看到。
- 打开开发者模式后可以测试，也可以截图识别或手动填写；数据只在本机保存，并且只在开发者模式下进入聊天上下文。

### 番茄钟

- **锁屏专注模式**：专注期间停留在全屏专注页，不可切到其他应用。
- **小窗计时模式**：进入画中画小窗，专注的同时可以继续使用手机。
- 后台计时与结束通知。

### 天气

- 基于 [Open-Meteo](https://open-meteo.com/) 的天气与预报数据。
- 城市手动搜索选择，不采集手机定位。
- AI 可结合天气主动提醒（带伞、降温等）。

### 手账与日记

- 日记与每日手账记录，支持本地图片和从聊天图片里选图。
- **倒数日 / 纪念日**：手账页入口，支持倒数、纪念日、每年重复，也可以在聊天里让小满添加。
- 小满日记：AI 视角的陪伴式日记。

### 其他

- **三个独立桌面小组件**：今日课表、今日花费、倒数日，分别查看，不挤在一个组件里；设置 → 桌面小组件可一键添加到桌面。
- **应用锁**：密码保护，退到后台超过设定时间后自动重新上锁。
- **备份与恢复**：ZIP 导出 / 导入，可定时自动备份。
- **三套 UI 风格**：暖纸 / 清雾 / 墨色，每套都有自己的深色模式，可设置深色跟随系统或手动切换。
- 运行日志、开发者选项。

## 界面结构

底部五个主入口：

| 入口 | 内容 |
| --- | --- |
| 首页 | 今日概览：课程、待办、天气与快捷入口 |
| 账本 | 收支记录、统计、账单导入、人情账本 |
| 小满 | AI 对话、AI 速记、长期记忆、小满日记 |
| 饮食 | 三餐记录、食物库、身体档案 |
| 手账 | 日记与每日手账 |

其他页面：课表、番茄钟、天气、设置（AI、备份、安全、主题、日志、关于）。

## 技术架构

```mermaid
flowchart TD
    UI["Jetpack Compose UI<br/>Navigation"] --> VM["ViewModel"]
    VM --> Repo["Repository 层"]
    Repo --> Room[("Room / SQLite<br/>账本 · 课表 · 记忆 · 聊天")]
    Repo --> DS[("DataStore<br/>设置 · API Key")]
    Repo --> Net["OkHttp"]
    Net --> AI["OpenAI 兼容接口"]
    Net --> Weather["Open-Meteo"]
    Work["WorkManager<br/>上课提醒 · 主动消息 · 自动日记 · 自动备份"] --> Repo
    Widget["桌面小组件"] --> Room
```

## 技术栈

| 分类 | 技术 |
| --- | --- |
| 语言 | Kotlin 1.9.24 |
| UI | Jetpack Compose（BOM 2024.06.00）、Material 3、Navigation Compose |
| 本地存储 | Room 2.6.1、DataStore Preferences 1.1.1 |
| 健康数据（实验） | Health Connect Client 1.1.0-alpha12 |
| 后台任务 | WorkManager 2.9.0 |
| 网络 | OkHttp 4.12.0、kotlinx.serialization 1.6.3、Jsoup 1.17.2 |
| 构建 | AGP 8.5.2、KSP、JDK 17 |
| 兼容性 | minSdk 26（Android 8.0）、targetSdk 34、compileSdk 35 |

## 项目结构

```
Xiaoman/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/                     # 食物库数据
│       ├── java/com/xiaoman/campus/
│       │   ├── MainActivity.kt
│       │   ├── XiaomanApp.kt
│       │   ├── data/                   # 数据层
│       │   │   ├── ai/                 # AI 客户端、提示词、操作执行、主动消息
│       │   │   ├── bill/               # 微信 / 支付宝 / 第三方 XLSX、CSV、TSV 账单导入
│       │   │   ├── db/                 # Room 数据库、DAO、实体
│       │   │   ├── schedule/           # 教务解析、节次时间
│       │   │   ├── pomodoro/           # 番茄钟状态管理
│       │   │   ├── weather/            # Open-Meteo 天气
│       │   │   ├── widget/             # 桌面小组件
│       │   │   ├── work/               # WorkManager 定时任务
│       │   │   └── ...                 # 账本、饮食、记忆、备份等仓库
│       │   └── ui/                     # Compose 界面
│       │       ├── home/ ledger/ food/ journal/
│       │       ├── chat/ quick/ schedule/ focus/ weather/
│       │       ├── settings/           # AI、备份、安全、主题、日志
│       │       └── theme/
│       └── res/                        # 图标、主题、小组件布局
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## 构建与运行

环境要求：

- Android Studio（推荐最新稳定版）
- JDK 17
- Android SDK 34

步骤：

1. 克隆仓库：

   ```bash
   git clone https://github.com/aisenrou/xiaoman-campus.git
   ```

2. 在项目根目录创建 `local.properties`，写入本机 SDK 路径：

   ```properties
   sdk.dir=C:/path/to/Android/Sdk
   ```

3. 用 Android Studio 打开项目并同步（项目未内置 Gradle Wrapper，Android Studio 会自动配置），或使用本机 Gradle 构建：

   ```bash
   gradle assembleDebug
   ```

4. 产物位于 `app/build/outputs/apk/debug/`。

> 出于仓库体积考虑，构建产物与 APK 不纳入版本管理。

## AI 接口配置

进入「设置 → 小满 AI」填写：

| 配置项 | 说明 |
| --- | --- |
| 接口地址 | 默认 `https://api.openai.com/v1`，可替换为任意 OpenAI 兼容服务 |
| API Key | 仅保存在本机 DataStore 中 |
| 模型 | 填写所使用服务的模型名称 |
| 最大回复 token / 温度 | 控制回复长度与发散程度 |
| 识图接口（可选） | 独立的 vision 接口地址与 Key |

DeepSeek 示例：

| 配置项 | 值 |
| --- | --- |
| 接口地址 | `https://api.deepseek.com/v1` |
| 模型 | `deepseek-chat` |
| API Key | 在 [platform.deepseek.com](https://platform.deepseek.com) 注册、充值后，进入 API Keys 创建 |

> 不强制使用 DeepSeek，任何 OpenAI 兼容接口都可以。开启 AI 功能前，请确认对应服务的计费方式与隐私政策。

## 数据与隐私

- 账本、饮食、课表、身体档案、番茄钟、待办、长期记忆、聊天记录和小满日记默认仅存储在本机应用私有目录。
- 应用不申请定位权限。网络用于天气和自备 AI 接口，通知用于提醒与主动消息；番茄钟和定时任务会使用唤醒锁、开机广播与前台服务。
- 天气城市由用户手动选择；图片仅在你开启识图后才会发送到所配置的接口。
- 备份 ZIP 由你主动创建或按设置自动创建，保存在本机可访问目录。
- 项目代码中不包含任何 API Key 或服务端密钥。

## 常见问题

**Q：打开后 AI 不说话？**
A：需要先在「设置 → 小满 AI」中填写接口地址、模型和 API Key。

**Q：换手机怎么迁移数据？**
A：在旧手机「设置 → 备份」导出 ZIP，在新手机导入即可。

**Q：账单导入支持哪些格式？**
A：新版微信导出的 XLSX、支付宝导出的 CSV，以及常见记账 App 导出的 XLSX / CSV / TSV。有表头会按表头识别，没有表头也会按内容自动判断时间和金额列；导入前会解析并去重，预览确认后才写入。

**Q：为什么仓库里没有 APK？**
A：构建产物不纳入版本管理，可按上文步骤自行构建安装。

**Q：支持 iOS 吗？**
A：目前仅支持 Android。

## 参与贡献

1. Fork 本仓库并新建分支，例如 `feat/xxx`。
2. 保持现有代码风格，提交信息写清楚改动内容。
3. 提交前本地构建通过，再发起 Pull Request。

欢迎提交 Issue 反馈问题或建议。

## 免责声明

本项目为个人学习与校园生活辅助项目。AI 生成内容不代表开发者观点；使用第三方 AI 接口产生的费用与风险由使用者自行承担。请勿将本项目用于违法违规用途。

## 开发者与投稿

- 开发者：**senrou**
- 本软件投稿 **TRAE 高校大赛**
- 投稿人：**@senrou**
- 抖音号：**senrou**
- GitHub：[aisenrou](https://github.com/aisenrou)

小满的初衷是做一个能陪大学生过日子的本地朋友，而不是把用户数据变成产品。

## 致谢

感谢 **hy:五彩星空** 对课表、记账、饮食和日记提出的具体意见。  
感谢 **hy:盼子鸭** 提出动画不连贯的问题，帮助小满把滑动和过渡调顺。  
也感谢每一个认真使用、认真提出问题的你。小满不是一次做完的，它是在一条条具体反馈里慢慢长出来的。

---

当前版本：**v1.6.0**
