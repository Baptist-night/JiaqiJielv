# 假期节律（Android 原生项目）

本项目是可在 Android Studio 中打开并构建的原生 Android 应用源码，最低支持 Android 8.0（API 26）。应用默认离线保存日程和打卡记录，不需要注册账号。

## 下载安装

正式版 APK 发布在 [GitHub Releases](https://github.com/Baptist-night/JiaqiJielv/releases)，下载最新版 `JiaqiJielv-*.apk` 后在 Android 设备上安装即可。正式版使用统一发布签名，后续版本可直接覆盖升级。源码以 MIT 许可证开源，见 `LICENSE`。

## 界面

| 今日 | 周模板 | 统计（深色） | 总结 |
| --- | --- | --- | --- |
| ![今日](docs/screenshots/today.png) | ![周模板](docs/screenshots/week-template.png) | ![统计](docs/screenshots/stats-dark.png) | ![总结](docs/screenshots/summary.png) |

## 本版功能

### 假期计划与日程
- 首次启动四步引导，可跳过；设置假期名称、开始日期和结束日期。
- 内置每日模板：07:00 起床、晨间运动 30 分钟、早餐 30 分钟、学习 3 段、多邻国 15 分钟、午餐与休息 1 小时、游戏 1 小时、晚餐 1 小时、21:00 睡觉；刷视频项目默认关闭，可自行启用。
- 新增、编辑、删除任务；设置名称、时间、分类、颜色、统计方式和启用状态。
- 一周日期选择与每日进度概览；可查看某一天的任务列表。
- 支持上移、下移和拖动任务排序；检测任务时间重叠。
- 将当前日期日程批量复制到指定起止日期，覆盖目标日期原安排前会在对话框明确提示。
- 周模板：为每个星期设置一套安排，到那天自动套用；某一天单独改过以那天为准。
- 任务类别（学习/运动/生活/娱乐/其他），统计页按类别汇总。
- 每日任务完成打卡；记录实际时长和备注。

### 统计与屏幕使用情况
- 周完成任务数、记录时长、学习时长、运动时长和每日进度；连续打卡、近 4 周完成率趋势、本月汇总、分类统计。
- 读取 Android 系统提供的最近 24 小时应用前台使用时长。首次使用需在系统设置中手动授予“使用情况访问权限”；不同品牌系统的统计口径可能不同。
- 不读取电池使用统计。

### 总结与本地分析
- 本地分析（设备上计算、不联网）：本周与上周完成率、最佳/当前连续打卡、最常落下的任务。
- 生成每日或每周数据摘要，通过 Android 系统分享面板交给用户自己选择的 AI 应用。
- 可粘贴并保存 AI 短评和关键词。
- 不提供 AI 账号登录，不采集或保存密码、API Key；不会自动向第三方发送数据。

### 小组件、提醒与应用快捷启动
- 桌面小组件（标准与紧凑两种）显示今日完成进度和下一项任务，点击可打开应用。
- 深色模式：跟随系统 / 浅色 / 深色，设置页切换。
- 备份导出/导入为文件（系统文件选择器），也保留粘贴文本方式。
- 可在设置中开启任务开始提醒；Android 13 及以上需要允许通知。重启设备后会重新安排提醒。
- 编辑任务时可从已安装应用列表中选择关联应用；任务卡片会显示快捷启动按钮。

## 构建环境
- Android Studio（建议最新稳定版）
- JDK 17（Android Studio 自带 JBR 17 通常可用）
- Android SDK Platform 35
- Android SDK Build-Tools（通过 SDK Manager 安装）
- Gradle 8.9（项目脚本会在 Windows 一键构建时自动下载）

## 最简单的 APK 打包方法（Windows）
1. 在电脑安装 Android Studio。
2. 克隆或下载本仓库。
3. Android Studio -> Open，选择仓库根目录。
4. 等待 Gradle Sync 完成；首次构建需要网络下载 Gradle 和 Android 依赖。
5. 双击项目根目录的 `build-apk.bat`；或者在 Android Studio 选择 Build -> Build Bundle(s) / APK(s) -> Build APK(s)。
6. APK 输出位置：`app/build/outputs/apk/debug/app-debug.apk`。
7. 将 APK 传到 Android 平板安装。首次侧载时按系统提示允许该来源安装应用。

`build-apk.bat` 会优先使用 Android Studio 自带 JDK，检查 Android SDK Platform 35，写入 `local.properties`，下载 Gradle 8.9 并执行 `assembleDebug`。若 SDK 不在默认目录，请设置 `ANDROID_HOME` 环境变量。

## 权限说明
- 屏幕使用情况：用户主动进入系统“使用情况访问权限”设置页授权。
- 通知：用户开启任务提醒时，Android 13 及以上会请求通知权限。
- 不申请电池统计权限，不声明 INTERNET 权限。

## 数据与隐私
- 日程、设置、打卡和点评保存在应用本地 SharedPreferences。
- `android:allowBackup="false"`，应用关闭 Android 自动备份。
- AI 分享仅在用户主动点击分享按钮后，通过系统分享面板交给所选应用。
- 设置中可导出完整数据备份文本，并可粘贴备份文本覆盖导入；导出和导入都由用户主动操作。

## 1.1.1 修复
- 默认任务使用固定 ID 并在首次读取时保存，避免打卡记录与默认任务对不上。
- 切换到「今日」页时回到当天日期；每日与每周 AI 点评分开保存。
- 任务编辑校验结束时间不能早于开始时间，并显示具体错误。
- 统计与小组件只计算仍存在且已启用的任务，小组件的下一项会跳过已完成任务。
- 新增数据备份导出与导入。

## 当前验证状态
1.2.0 起使用统一发布签名构建正式版 APK；编译由 GitHub Actions 在推送到 `main` 后验证，打 `v*` 标签时自动发布到 GitHub Releases。真机行为仍建议在平板上实际使用确认。

## 手机端云端构建 APK（无需电脑）

项目已附带 GitHub Actions 工作流：`.github/workflows/android-apk.yml`。源码直接位于仓库根目录，推送到 `main` 后，GitHub Actions 会在云端安装 JDK、Android SDK 和 Gradle，用发布签名构建正式版 APK；推送 `v*` 版本标签时，APK 会自动发布到 GitHub Releases 供下载。发布密钥只保存在 GitHub Actions Secrets 中，不在仓库里。

此流程不需要在手机上安装 Android Studio、SDK 或 Gradle。GitHub Free 个人账号有每月免费的 Actions 用量和 Codespaces 用量，具体额度及限制以 GitHub 账户页面为准。不要为本项目添加付款方式或提高支出限额；如果免费额度用完，等待额度重置即可。
