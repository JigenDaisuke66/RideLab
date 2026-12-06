<div align="center">

<img src="docs/assets/banner.jpg" alt="RideLab Banner" width="100%" />

# RideLab

**免费、开源、完全本地化的 Android 原生室内骑行码表**

边看剧/刷 B 站边骑台（透明悬浮窗） · 蓝牙 ERG 控阻 · 锁屏后台 1 Hz 录制 · 多轨联动遥测 · 本地隐私 AI 教练

[![下载安装包](https://img.shields.io/badge/下载-最新%20APK-35D0BA?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JigenDaisuke66/RideLab/releases)
[![开源协议: MIT](https://img.shields.io/badge/License-MIT-blue?style=for-the-badge)](LICENSE)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin + Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://developer.android.com/compose)

[English](README.md) · [简体中文](README.zh-CN.md) · [繁體中文](docs/i18n/README.zh-TW.md) · [日本語](docs/i18n/README.ja.md) · [Español](docs/i18n/README.es.md) · [Português (Brasil)](docs/i18n/README.pt-BR.md) · [Français](docs/i18n/README.fr.md)

</div>

---

## 为什么做 RideLab？

只是想在家踩骑行台稳住 ERG 功率、顺便刷刷 B 站或追剧，却不想每月给骑行软件交高昂会员费？

**RideLab** 使用原生 Kotlin 与 Jetpack Compose 打造，**无需注册账号、无广告、无云端绑定、完全免费开源**。蓝牙连接、1 Hz 后台记录、训练分析与导出备份全部在你的手机本地完成。

<div align="center">
  <img src="docs/assets/showcase.jpg" alt="RideLab 界面预览" width="100%" />
  <sub><i>界面视觉预览 — 实时 7 区间功率仪表盘、跨应用悬浮窗胶囊（边看视频边骑台）与多轨联动历史战报。</i></sub>
</div>

---

## 核心特性

- **⚡ 实时功率区间仪表盘** — 实时功率、心率、踏频、计时与最近 5 分钟渐变遥测曲线；设置 FTP 后自动呈现 **7 区间动态渐变辉光与区间进度条**，扫一眼即知训练强度。
- **🪟 跨应用透明悬浮窗胶囊** — 骑台看剧神器！悬浮在其他 App 上层显示计时、按 FTP 区间着色的功率柱、心率与踏频，支持自由拖动、折叠模式、等比缩放与透明度调节。
- **🎛️ 安全可控的 ERG、Zwift `.zwo` 课程导入与内置训练** — 支持精确数字输入、±5 W 微调、显式点击应用与按骑行台记忆目标（重连绝不自动下发阻力）；内置结构化课程与 FTP Ramp Test，**支持导入 Zwift `.zwo` 课程文件**（含强度轮廓预览、预计 TSS、目标踏频与定时 `<textevent>` 教练提示）。
- **🔋 可靠的后台/锁屏录制** — 由前台服务（`RideRecordingService`）独立持有 BLE 连接与约 1 Hz Room 本地持久化，切后台、看视频、锁屏、旋转屏幕均不丢数据；支持暂停/继续且结束录制后保留设备连接。
- **📊 专业级历史战报与多轨联动分析** — 首屏战报展示时长、NP / TSS / IF、热量消耗与食物换算；**多轨叠加遥测图**支持同屏叠加对比功率 + 心率 + 踏频、显示 FTP 基准线并通过手指滑动游标同步读取三项实时数值；内建堆叠功率/踏频区间分布与可双向点选联动的 **PDC 曲线 + 最佳功率/PR 记录**。
- **🤖 可选本地隐私 AI 教练** — 仅在用户主动点击时运行，使用自带的 API Key（支持 OpenAI、Anthropic、Gemini、DeepSeek、通义千问、Kimi、Ollama、LM Studio 等）以只读 SQLite 权限分析你的历史骑行记录；绝不自动上传，无写入或控阻权限。
- **📦 完整数据自主权** — 支持单次 `.csv`、全量 CSV `.zip` 导出，以及包含完整采样与历史 FTP/体重快照的 `.ridelab` 一键备份与合并恢复。
- **🎨 个性化与多语言** — 5 套主题配色、浅色/深色/跟随系统模式，完整支持简体中文、English、繁體中文、日本語、Español、Português (Brasil)、Français 七种语言。

---

## 快速开始

1. **安装应用**：前往 [**Releases 页面**](https://github.com/JigenDaisuke66/RideLab/releases) 下载最新 APK 安装（需 **Android 12 / API 31 及以上** 且支持 BLE），或通过 Android Studio 从源码运行。
2. **连接设备**：开启蓝牙并授予附近设备权限，在首页分别选择你的骑行台与心率带。
3. **开始骑行**：点击 **开始骑行**（建议允许通知以保障后台录制稳定），手动调整 ERG 目标或从课程库启动训练。
4. **开启悬浮窗看剧**：在骑行页顶部工具栏开启悬浮窗（需授予“显示在其他应用上层”权限），即可切到 B 站、视频 App 边看边踩。

---

## 设备兼容性

RideLab 依据设备实际暴露的 GATT 服务与特征判断能力，不以设备名臆测兼容性；功率测量与 ERG 控阻严格解耦：

| 设备 / 协议 | 当前支持行为 | 验证状态 |
| --- | --- | --- |
| **ThinkRider 智骑 X2 MAX** | Cycling Power 功率/踏频 + FE-C over BLE ERG（50–2000 W）+ 自动结构化课程 | 已实机完整验证的主要设备 |
| **标准 FTMS 骑行台** | Indoor Bike Data + 手动 ERG（需具备控制特征与有效功率范围） | 已完成协议实现与单测，欢迎提交实机测试报告 |
| **其他 FE-C over BLE 骑行台** | 识别到完整 FEC1/FEC2/FEC3 布局时提供保守 50–200 W 手动 ERG | 未实机验证，暂不开放自动课程 |
| **仅 Cycling Power 功率计** | 标准功率及曲柄踏频测量 | 仅测量，不推断 ERG 能力 |
| **标准 BLE 心率带** | 标准 Heart Rate Service（`0x180D`），支持 UINT8/UINT16 | 已验证与骑行台同时稳定运行 |

> 完整能力判断规则与新设备安全测试指南请见 [docs/TRAINER_COMPATIBILITY.md](docs/TRAINER_COMPATIBILITY.md)。

---

## 导出与备份

| 文件格式 | 用途 | 支持恢复回 RideLab |
| --- | --- | --- |
| 单次 `.csv` | 使用 Excel / WPS / Python 查看单次 1 Hz 采样 | 否 |
| 全量 CSV `.zip` | 导出 `summary.csv` 汇总表与全部单次骑行 CSV | 否 |
| `.ridelab` 备份包 | 换机迁移、完整历史备份（含采样与历史 FTP/体重快照） | **支持**（智能合并，不覆盖正在进行的骑行） |

---

## 从源码构建

```bash
git clone https://github.com/JigenDaisuke66/RideLab.git
cd RideLab
```

使用 Android Studio（推荐内置 **JDK 21**）打开项目，同步 Gradle 并在真机上运行 `app` 模块。

运行全部单元测试与编译检查：

```powershell
# Windows PowerShell
.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin

# macOS / Linux
./gradlew :app:testDebugUnitTest :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin
```

### 目录结构

```text
app/src/main/java/com/isaac/ridelab/
├── ble/          原生 BLE 扫描、FTMS / FE-C / Cycling Power / 心率适配
├── service/      RideRecordingService（连接持有、1 Hz 录制、悬浮窗生命周期）
├── workout/      内置训练课程与 FTP Ramp Test 控制器
├── data/         Room 数据库、Repository 与本地偏好存储
├── analytics/    NP/IF/TSS、功率区间、PDC、PR 与能量估算（纯逻辑可单测）
├── ai/           可选本地只读 AI 教练（SQL 守卫、多模型协议适配）
├── export/       单次 CSV、全量 ZIP 与 .ridelab 备份恢复
├── locale/       七语言切换与持久化策略
└── ui/           Jetpack Compose 页面、ViewModel、交互式图表、主题与悬浮窗
```

---

## 文档与参与贡献

- 设计与说明文档：[项目概览](docs/PROJECT.md) · [UI 架构](docs/UI_ARCHITECTURE.md) · [AI 分析与隐私边界](docs/AI_ANALYSIS.md) · [设备兼容性指南](docs/TRAINER_COMPATIBILITY.md) · [路线图](docs/ROADMAP.md)
- 各阶段验证记录：[docs/verification/](docs/verification/)

非常欢迎通过 [Issues](https://github.com/JigenDaisuke66/RideLab/issues) 提交新骑行台型号的实测反馈、Bug 报告或 Pull Request！反馈硬件问题时请附带手机型号、Android 版本、骑行台型号/固件与 `RideLabGatt` / `RideLabWorkout` / `RideLabOverlay` 相关日志。

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。

<div align="center">
  如果 RideLab 让你的室内骑行台训练更轻松有趣，欢迎点个 ⭐ Star 支持一下！
</div>
