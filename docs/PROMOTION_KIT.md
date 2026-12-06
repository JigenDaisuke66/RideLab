# RideLab GitHub 配置与社区推广文案包

## 1. GitHub 仓库右侧 About（点击主页右上角齿轮设置）

- **Description（英文简介，建议直接复制）**：
  `Free, open-source, offline-first Android indoor cycling dashboard with BLE ERG control (FTMS/FE-C), floating HUD over video apps, 1 Hz background recording & local AI coach.`
- **Topics（直接逐个粘贴标签）**：
  `android`, `kotlin`, `jetpack-compose`, `indoor-cycling`, `smart-trainer`, `bluetooth-le`, `ble`, `ftms`, `erg`, `cycling-computer`, `thinkrider`, `offline-first`
- **Social Preview（社交分享预览图）**：
  进入仓库 `Settings` → `General` → `Social preview` → 上传 `docs/assets/banner.jpg`，这样把 GitHub 链接发到微信、小红书、Twitter、Reddit 时都会自动带炫酷卡片大图！

---

## 2. 国内骑友社区文案（小红书 / B 站 / 贴吧 / 知乎）

> 配图建议：直接用 `docs/assets/showcase.jpg` + 1 张自己手机连骑行台边看 B 站边骑的实拍图。

**标题参考**：
不想再给骑行软件交月费了，自己写了个免费开源的安卓骑行台 App（带悬浮窗边看剧边控阻！）

**正文参考**：
平时在家踩骑行台，大多数时候就是想稳住 ERG 功率刷个 B 站或者追追剧，不想每次都开着高月费的 3D 软件。干脆自己用 Kotlin + Jetpack Compose 撸了一个纯本地免费的 Android 室内骑行码表 **RideLab**，现在直接 MIT 开源：

- **悬浮窗看剧神器**：半透明胶囊悬浮在任意视频 App 上方，实时看计时、按 FTP 区间着色的功率柱、心率和踏频，还能折叠/调透明度。
- **蓝牙直连 ERG 控阻**：支持智骑 ThinkRider X2 MAX（FE-C over BLE）及标准 FTMS 骑行台、蓝牙心率带；支持手动 ±5W 调阻、内置训练课程和 FTP Ramp 测试。
- **锁屏后台 1 Hz 不丢数据**：独立前台服务保活，切应用、锁屏照常记录。
- **专业骑行战报 + 本地 AI 教练**：带 NP / IF / TSS、功率+心率双轨叠加拖动查点、PDC 功率持续时间曲线与 PR 对比，还能填自己的 API Key（DeepSeek/千问/Kimi/OpenAI 等）做纯本地只读复盘分析。
- **零账号、无广告、完全免费开源**，支持 CSV 和完整备份导出。

项目开源在 GitHub：`https://github.com/JigenDaisuke66/RideLab`
欢迎各位骑友体验提建议，如果好用麻烦顺手点个 Star 支持一下！

---

## 3. 程序员社区文案（V2EX 分享创造 / 掘金 / 阮一峰周刊）

**标题参考**：
开源了一个原生 Android 室内骑行码表 RideLab（Kotlin + Compose + 原生 BLE FTMS/FE-C + 本地只读 AI 教练）

**正文要点**：
- 纯原生 Kotlin + Jetpack Compose，minSdk 31，无第三方 BLE 封装，直接实现标准 FTMS (`0x1826`)、Cycling Power (`0x1818`)、Heart Rate (`0x180D`) 及 FE-C over BLE 控制协议。
- 架构清晰：`RideRecordingService` 统一持有长连接与 1 Hz Room 录制；Compose 纯展示；纯 Kotlin 分析层计算 NP/IF/TSS/PDC/7 区间。
- 亮点功能：跨应用 Canvas 悬浮窗胶囊 HUD、历史详情多轨同轴游标查点、只读 SQLite 守卫的本地隐私 AI 分析（支持兼容模式与 Tool Calling）。
- 仓库地址：`https://github.com/JigenDaisuke66/RideLab`（MIT 协议）

---

## 4. 海外社区英文文案（Reddit `r/indoorcycling` / `r/Velo` / `r/androidapps`）

**Title**:
I built RideLab — a free, open-source, offline Android indoor cycling dashboard with a floating HUD so you can watch YouTube/Netflix while holding ERG targets

**Body**:
Hey everyone! I got tired of paying monthly subscriptions just to hold ERG watts while watching videos on my phone, so I built **RideLab** — a native Kotlin & Jetpack Compose indoor cycling app for Android (12+).

**Highlights:**
- **Floating Capsule HUD**: Draggable, semi-transparent overlay (timer, FTP-colored power bars, HR, cadence) that stays on top of YouTube / Netflix / any app.
- **No Accounts, No Cloud, MIT Open-Source**: All 1 Hz ride samples stay locally in Room SQLite with CSV / ZIP / full backup export.
- **BLE Trainer & HR Support**: Verified on ThinkRider X2 MAX (FE-C over BLE), with FTMS & standard BLE HR support. Safe manual ERG (±5 W + explicit Apply) and built-in workouts / FTP Ramp Tests.
- **Post-Ride Analytics**: NP / IF / TSS, dual/triple-track overlay telemetry with scrubbing HUD, stacked power/cadence zones, and interactive PDC / PR tracking.
- **Optional Bring-Your-Own-Key AI Coach**: Read-only local SQLite analysis (OpenAI, Claude, Gemini, DeepSeek, Ollama, etc.) — never uploads automatically.

GitHub (APK in Releases): `https://github.com/JigenDaisuke66/RideLab`
Would love feedback and trainer compatibility reports from the community!
