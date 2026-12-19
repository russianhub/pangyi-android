# 旁译俄语 · Pangyi for Android

**旁译俄语**原生安卓版（Kotlin + Jetpack Compose + Material 3），1:1 对标 `russianhub/pangyi-ios`（`main @ 357c3fd`）旗舰版，并在此基础上加入安卓原生专属体验升级。

## 核心亮点
- **零下载内置 21 万+ 离线双语词库**：GitHub Actions 自动打包 `pangyi-ru-210k-v2.sqlite`（21 万俄汉）与 `pangyi-zh-ru-v2.sqlite`（9.8 万汉俄），搭配 `core-lexicon.json` 瞬时兜底。
- **安卓专属 · 系统全局划词查词（`ACTION_PROCESS_TEXT`）**：在任意 App（微信、浏览器、PDF 等）中选中俄语/中文词汇，点击菜单「旁译查词」即可弹窗秒查离线词库、标红重音并原速/`0.7×` 慢读。
- **安卓专属 · Material You 动态壁纸取色** + 全局字号/红标重音/语速/艾宾浩斯强度 100% 联动。
- **33 俄语字母系统**：元音/辅音/符号分类、印刷体与手写斜体同屏对照、99 例词、原速/`0.7×` 慢速朗读与 10 题趣味测验。
- **艾宾浩斯复习驾驶舱**：2×2 状态卡片、12 周（84 天）俄语学习热力图、段位徽章与生词本联动。

## 构建与 CI
- `.github/workflows/android-ci.yml`：PR 与 Push 自动运行单元测试与 Debug APK 校验。
- `.github/workflows/build-android-apk.yml`：自动注入 21 万俄汉 + 9.8 万汉俄 SQLite 离线词库，输出开箱即装的 `Pangyi-Android-Flagship.apk`。
