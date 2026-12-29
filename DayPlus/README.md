# 朝夕打卡增强版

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

## 联网操作与自测记录

1. 在增强版进入“联网阅读”中的“在线诗句”，查看响应状态、接收时刻和接口域名。首次请求和每次点按“联网换一句”均调用真实 HTTPS 接口。2026 年 12 月 29 日实测，19:29:26 从 v1.jinrishici.com 获得白居易《放言五首·其五》，19:29:37 从 v1.hitokoto.cn 获得李贺《雁门太守行》。两次均为 HTTP 200。
2. 收藏诗句，切至飞行模式并关闭 Wi-Fi，点“联网换一句”。此时显示联网失败及上次获取的结果，仍可在“我的收藏”中打开李贺诗句。恢复网络，点击“重新联网获取”，19:30:09 收到 HTTP 200，作品变为苏轼《减字木兰花·春月》。接口随机返回，实际复测的作者、诗句和时间会不同。
3. “每日唐诗”加载 chinese-poetry 的整本诗集，按本地日期选诗。点“再读一首”使用当前诗集。“读完了，记录今日阅读”需要本人确认，首次确认后新建或复用“每日阅读”。联网请求不上传个人习惯或收藏。
4. 从首页进入 P2 打卡周报，也可在支持快捷方式的桌面长按应用图标进入。示例三项加“每日阅读”共四项。实测从周报中完成饭后散步，进度从 1/4 变为 2/4，首页同步，系统文件选择器保存的 CSV 合计为 50%。

请求使用 https://v1.jinrishici.com/all.json 和 https://v1.hitokoto.cn/?c=i&encode=json 。唐诗集来自 https://github.com/chinese-poetry/chinese-poetry 的全唐诗目录。核心源码位于 app/src/main/java/cn/edufy 下的 daily/OnlineVerse.kt、daily/Reading.kt、daily/ui/ReadingActivity.kt 和 week/WeekViewModel.kt。

## 单元测试

Android 16 模拟器用于操作验证。下列为本地 JUnit 用例，全部通过。

- ReadingRulesTest.aDayChoosesOnePoem
- ReadingRulesTest.wrapOnNextDay
- ReadingRulesTest.acceptValidPoemOnlyWithinDisplayLimit
- ReadingRulesTest.emptyOrNullTextIsRejected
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
