# 朝夕打卡基础版

周昊诚　202305100108　物联网工程231

## 两个版本的区别

| 功能 | 基础版 1.1（DayBasic） | 增强版 2.1（DayPlus） |
|---|---|---|
| A2 习惯管理、补签、热力图、连续天数、每日提醒 | 支持 | 支持 |
| P2 独立周报、逐日状态、当日写回、CSV 导出 | 无 | 支持 |
| 联网获取诗句、换句、失败提示与重试 | 无 | 支持 |
| 每日唐诗、收藏与离线回看、阅读打卡 | 无 | 支持 |
| INTERNET 权限 | 未声明 | 已声明 |

两个版本使用不同应用标识，可同时安装，各自保存记录。增强版的周报和阅读打卡与增强版本身的习惯列表共用 Room 数据库。

## 构建方式

在 Android Studio 中打开所需版本的工程目录，使用 Android SDK 36、JDK 17 或兼容版本、Gradle Wrapper 8.14.3。首次同步需联网下载依赖。最低运行版本 Android 8.0（API 26）。

Windows 在工程根目录运行 gradlew.bat assembleDebug testDebugUnitTest，其他系统运行 sh gradlew assembleDebug testDebugUnitTest。默认调试包路径为 app/build/outputs/apk/debug/app-debug.apk。

## 本地功能与自测记录

添加三项示例习惯，点击阅读右侧对勾完成打卡，点击名称查看当前连续、最长连续和 12 周热力图。修改颜色后，记录保持 1/3。启用提醒时拒绝通知权限，首页仍提供应用内提示。完成饭后散步后，进度为 2/3。

源码在 app/src/main/java/cn/edufy/daily 下。DailyDatabase.kt 定义 Room 表，DailyViewModel.kt 处理状态与事务，Streaks.kt 计算连续天数，Reminders.kt 用 WorkManager 调度任务。系统省电策略可能使实际通知时间推迟。

## 单元测试

Android 16 模拟器用于操作验证。下列为本地 JUnit 用例，全部通过。

- StreaksTest.leapDayAndMonthTransition
- StreaksTest.emptyHistory
- StreaksTest.notYetCheckedToday
- StreaksTest.gapResetsCurrentButPreservesBest
