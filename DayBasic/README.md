# 朝夕打卡基础版

周昊诚　202305100108　物联网工程231

用 Android Studio 打开此目录，配置 Android SDK 36 与 JDK 17 或兼容版本。首次同步需要联网获取依赖，最低运行版本为 Android 8.0。Windows 在该目录运行 gradlew.bat assembleDebug testDebugUnitTest，其他平台运行 sh gradlew assembleDebug testDebugUnitTest。

## 操作与复现

首次使用可点击“添加 3 个示例习惯”。完成阅读后，从周报里的饭后散步明细点击“完成今日打卡”，回首页核对 2/3。导出 CSV 并核对合计 67%。

首页的铃铛可设置全局提醒。通知权限被拒时首页仍显示待办。长按桌面上的应用图标，选择“打卡周报”即可独立进入数据看板，需桌面支持应用快捷方式。

## 源码位置

app/src/main/java/cn/edufy/daily 下包含打卡界面、Room 数据库、提醒和连续天数算法。week 包含周报页面、图表、日期统计与 CSV 导出。本版未声明 INTERNET 权限。

## 测试记录

2026 年 12 月 29 日，Android 16 模拟器，API 36，分辨率 720 × 1440。以下为模拟器自测和本地 JUnit 结果。

添加三项示例后完成阅读并改色，保留 1/3。拒绝通知，仍可查看待办。从周报完成饭后散步，周报从 33% 更新到 67%，回首页为 2/3。导出文件三项习惯中两项已打卡，合计 67%。

共 8 项单元测试通过。

- StreaksTest.leapDayAndMonthTransition
- StreaksTest.emptyHistory
- StreaksTest.notYetCheckedToday
- StreaksTest.gapResetsCurrentButPreservesBest
- WeekReportTest.csvPreservesUnicodeAndQuotesAndProtectsFormulaPrefixes
- WeekReportTest.weekStartsOnMondayAndCanCrossTheNewYear
- WeekReportTest.onlyEligibleDaysCountAndDuplicatesAreIgnored
- WeekReportTest.historicalWeeksHaveTheirOwnPopulation
