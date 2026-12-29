# 朝夕打卡增强版

周昊诚　202305100108　物联网工程231

用 Android Studio 打开此目录，配置 Android SDK 36 与 JDK 17 或兼容版本。首次同步需要联网获取依赖，最低运行版本为 Android 8.0。Windows 在该目录运行 gradlew.bat assembleDebug testDebugUnitTest，其他平台运行 sh gradlew assembleDebug testDebugUnitTest。

## 操作与复现

首次使用先联网，从每日阅读收藏一首并确认读完。核对首页与周报各显示 1/1。关闭所有网络后重启应用，打开我的收藏核对全文，再恢复网络并刷新。

首页的铃铛可设置全局提醒。通知权限被拒时首页仍显示待办。长按桌面上的应用图标，选择“打卡周报”即可独立进入数据看板，需桌面支持应用快捷方式。

## 源码位置

app/src/main/java/cn/edufy/daily 下包含打卡界面、Room 数据库、提醒和连续天数算法。week 包含周报页面、图表、日期统计与 CSV 导出。增强版的 daily/Reading.kt 处理本地诗集与网络请求，daily/ReadingRules.kt 定义选诗规则。诗文来源为 https://github.com/chinese-poetry/chinese-poetry 的公开唐诗数据。

## 测试记录

2026 年 12 月 29 日，Android 16 模拟器，API 36，分辨率 720 × 1440。以下为模拟器自测和本地 JUnit 结果。

通过网络成功载入 366 首诗。收藏一首后切换作品并回到今日，确认后首页和周报均显示 1/1。开启飞行模式并关闭 Wi-Fi，强制停止再启动应用，缓存与收藏可用。联网刷新后保留收藏和打卡。

共 12 项单元测试通过。

- ReadingRulesTest.aDayChoosesOnePoem
- ReadingRulesTest.wrapOnNextDay
- ReadingRulesTest.noCatalog
- ReadingRulesTest.browseThenReturnToToday
- StreaksTest.leapDayAndMonthTransition
- StreaksTest.emptyHistory
- StreaksTest.notYetCheckedToday
- StreaksTest.gapResetsCurrentButPreservesBest
- WeekReportTest.csvPreservesUnicodeAndQuotesAndProtectsFormulaPrefixes
- WeekReportTest.weekStartsOnMondayAndCanCrossTheNewYear
- WeekReportTest.onlyEligibleDaysCountAndDuplicatesAreIgnored
- WeekReportTest.historicalWeeksHaveTheirOwnPopulation
