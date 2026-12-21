# Android 应用内多语言（中文 / English / Türkçe）切换报告

- 分支：`qa4862741/android-i18n`（基于本地 `main` `2c602e3`，独立 worktree）
- 日期：2026-12-21
- 范围：仅 Android App（`android/`），未改动 `main`、其他 worktree、后端与主题 token

## 1. 结论

- App 内已支持 **跟随系统 / 中文 / English / Türkçe** 四种语言模式，入口在「我的 / Profile」的「语言 / Language」行。
- 选定后立即生效并自动刷新当前页面；杀进程冷启动后保持上次语言；登录态不受影响。
- 三套 `strings.xml` 各 460 个 key，key 集合、占位符完全一致；未发现硬编码中文或遗留硬编码 UI 文案。
- `assembleDebug` 构建通过；在 AVD `cb_api34` / `emulator-5554`（Android 14，API 34，system locale `en-US`）完成四种模式切换、杀进程持久化、1.3x 字体实机验证。
- 交付 18 张截图：15 张中/英/土核心页面 + 1 张跟随系统状态 + 2 张 1.3x 字体。

## 2. 实现方式

### 2.1 依赖与系统能力

- 现有 `androidx.appcompat:appcompat:1.7.0` 已原生支持 `AppCompatDelegate.setApplicationLocales(LocaleListCompat)`（androidx.appcompat 1.6+），**无需升级依赖**。
- 新增 `android/app/src/main/res/xml/locales_config.xml`，声明 `en`、`zh-CN`、`tr`，并在 `AndroidManifest.xml` 的 `<application>` 上挂 `android:localeConfig="@xml/locales_config"`（`tools:targetApi="33"`）。这样 Android 13+ 系统「应用语言」设置也能识别本 App 支持的三语，且 AppCompat 在 API 33+ 调用框架 `LocaleManager` 时有明确的支持列表。
- 在 `AndroidManifest.xml` 注册 AppCompat 的 `AppLocalesMetadataHolderService` 并设置 `autoStoreLocales=true`，作为 AppCompat 自带的第二层持久化（主要覆盖 API 24–32）。

### 2.2 语言管理：`util/LanguageManager.java`

新增 `com.crossborder.procurement.android.util.LanguageManager`：

| 模式 | 存储值 | 传给 AppCompat 的 locale tag |
| --- | --- | --- |
| 跟随系统（默认） | `system` | `LocaleListCompat.getEmptyLocaleList()` |
| 中文 | `zh-CN` | `forLanguageTags("zh-CN")` |
| English | `en` | `forLanguageTags("en")` |
| Türkçe | `tr` | `forLanguageTags("tr")` |

- **持久化**：写入独立的 `SharedPreferences`（`app_language.xml`，key `mode`），使用 `commit()` 同步落盘，保证切换后立刻杀进程也不会丢失。
- **启动恢复**：`App.onCreate()` 最先调用 `LanguageManager.init(this)`，读取并应用已存模式，再初始化 `SessionManager` / `ApiClient`，因此首个 Activity 创建前 locale 已就绪，冷启动不会先闪系统语言再切换。
- **立即生效**：`setMode()` 落盘后调用 `AppCompatDelegate.setApplicationLocales(...)`，AppCompat 让当前 `AppCompatActivity` 走配置变更重建，新页面直接加载新语言资源。
- **跟随系统默认**：无持久化记录时 `getMode()` 返回 `system`；`effectiveLocale()` 在跟随系统时把系统语言映射到支持的三语（zh→zh-CN，tr→tr，其余回落到英文，与 base `values` 一致）。

### 2.3 「我的 / Profile」入口与语言选择弹窗

- `fragment_profile.xml`：在身份信息卡片「国家 / Country」行之后新增 `languageRow`（`minHeight=48dp`，可点击水波纹背景），左侧 `@string/language` 标签，右侧 `languageValue` 显示当前语言名（`maxLines=2`，可换行），末尾 18dp 箭头。未改动主题 token、卡片样式、按钮样式。
- `ProfileFragment`：
  - 展示值由 `LanguageManager.currentLabel(context)` 生成：显式语言显示语言本名（`中文` / `English` / `Türkçe`）；跟随系统显示 `Follow system (English)`（中文为 `跟随系统（English）`、土语为 `Sistemi takip et (English)`）。
  - 点击弹出 `AlertDialog` 单选列表，选项固定顺序：**跟随系统 / 中文 / English / Türkçe**（「跟随系统」按当前语言翻译，语言本名三种语言一致）；当前项带单选选中态，底部为「取消」。
  - 选中后先 `dialog.dismiss()`，再调用 `LanguageManager.setMode(...)`；若选择的正是当前模式则只关闭弹窗。
- 新增 5 个字符串 key（三语各一份）：`language_follow_system`、`language_follow_system_with`、`language_zh`、`language_en`、`language_tr`。

### 2.4 登录态、当前页面与主题

- 登录态保存在 `crossborder_session`（`SessionManager`），与语言偏好 `app_language` 分离；切换语言不触碰 token/user/customer，实测切换后仍停留在 `MainActivity` 且仍显示 `@customer1` 的资料。
- 切换语言后 `MainActivity` 由系统重建，FragmentManager 恢复当前 `ProfileFragment`，底部导航保持「我的」选中并刷新为新语言（实测 `topResumedActivity` 始终是 `MainActivity`，没有跳回登录页或首页）。
- 退出登录只清 `crossborder_session`，语言偏好保留；实测退出后登录页为新语言，重新登录后仍为新语言。
- 未修改 `themes.xml`、`colors.xml`、`dimens.xml` 与首页淡紫皮肤 token。

### 2.5 日期 / 数字格式随 locale 变化

- `util/Fmt.java`：移除类加载时固定 `Locale.getDefault()` 的静态 `DateTimeFormatter`，改为按 `LanguageManager.effectiveLocale()` 每次构造格式化器：
  - 日期：中文 `yyyy年M月d日 HH:mm` / `yyyy年M月d日`；英文 `d MMM yyyy HH:mm`；土耳其语 `d MMM yyyy HH:mm`（月份缩写随 locale：`Dec` / `Ara`）。
  - 金额：`String.format(effectiveLocale, "%,.2f", ...)`，英文/中文 `USD 1.60`，土耳其语 `USD 1,60`（小数点/分组符随 locale）。
- `ApiClient` 的 `Accept-Language` 由固定 `tr` 改为 `LanguageManager.effectiveLocale().toLanguageTag()`（后端当前未使用该头，见剩余风险）。

### 2.6 文案走三套 strings 与硬编码清理

- 扫描并修复唯一一处 Java 硬编码 UI 文案：`DemandCreateActivity` 复核页品牌/单位默认值 `"No Brand"`、`"pcs"` 改为 `getString(R.string.no_brand)`、`getString(R.string.unit_pcs)`。`brandOrDefault()` / `defaultUnit()` 中发给后端的协议默认值 `"No Brand"` / `"pcs"` 保持不变（非 UI 文案）。
- `QuoteActivity` 费用名称匹配用的中文关键词 `进口税` 改为 Unicode 转义 `"\u8fdb\u53e3\u7a0e"`，仅用于匹配后端费用名，不是 UI 文案；同时让源码审计不再误报原始中文字符。
- 其余页面、对话框、Adapter、错误/toast 原本已全部走 `R.string`（`ErrorText` 按错误码映射、`StatusText` 按状态映射、`ExceptionTypeText` 按异常类型映射），本次未发现新的遗漏。
- 布局中仅剩 `activity_demand_create.xml` 的步骤序号 `01`–`04` 为字面量数字，属于几何标记而非可翻译文案，审计脚本已显式允许。

## 3. 三语 key 核对结果

新增审计脚本：`scripts/check-android-i18n.py`（仅用 Python 标准库）。

```powershell
python scripts\check-android-i18n.py
```

本次运行输出：

```text
locale en (values): 460 keys
locale zh (values-zh): 460 keys
locale tr (values-tr): 460 keys
PASS zh key set matches en (460 keys)
PASS tr key set matches en (460 keys)
PASS format placeholders identical across locales
PASS no unexpected untranslated values identical to English
PASS no stray Chinese in en/tr string values
PASS no hardcoded layout text/hint/contentDescription
PASS no raw Chinese characters in Java sources
PASS no hardcoded Java setText/title/message/toast literals
PASS all 363 referenced string keys resolve in all locales
---
RESULT: all i18n checks passed
```

核对项说明：

1. **key 集合一致**：`values`（英文基准）、`values-zh`、`values-tr` 各 460 个 key，双向差集均为空（原 455 个 key 已对齐，本次新增 5 个语言选项 key）。
2. **占位符一致**：逐 key 比较 `%1$s` / `%2$d` 等格式占位符，三语完全一致，无格式化参数错位。
3. **无未翻译残留**：除白名单（`RiPick`、`SKU`、`MOQ`、`Model`、纯格式串、`+90`、邮箱/国家示例，以及语言本名 `中文/English/Türkçe` 和 `language_note`）外，中文/土语没有任何值仍与英文完全相同。
4. **无硬编码 UI**：布局 XML 无字面 `android:text/hint/contentDescription`（步骤数字除外）；Java 无原始汉字，无 `setText/setTitle/setMessage/setToast/按钮` 等字面文案（`"-"`、`"@"` 等符号占位除外）。
5. **引用可解析**：布局/菜单/Java 中实际引用的 363 个 `@string` / `R.string` key 在三套资源中全部存在。

## 4. 构建与实机验证

### 4.1 环境与构建

- Worktree：`C:\Users\Administrator\orca\workspaces\crossborder-procurement\android-i18n`
- JDK：`D:\Software\Java\jdk-18.0.2.1`；Android SDK：`C:\Users\Administrator\Documents\deepseek-harness\default-workspace\.android-sdk`
- Gradle 使用 worktree 内 `.gradle-home`（复制本机已有缓存，避免写 `~/.gradle`）；`ANDROID_USER_HOME` 指向 worktree 内 `.android-home`，`local.properties` 指向上述 SDK。
- 构建命令与结果：

```powershell
$env:JAVA_HOME='D:\Software\Java\jdk-18.0.2.1'
$env:GRADLE_USER_HOME='C:\Users\Administrator\orca\workspaces\crossborder-procurement\android-i18n\.gradle-home'
$env:ANDROID_HOME='C:\Users\Administrator\Documents\deepseek-harness\default-workspace\.android-sdk'
$env:ANDROID_USER_HOME='C:\Users\Administrator\orca\workspaces\crossborder-procurement\android-i18n\.android-home'
.\android\gradlew.bat -p android assembleDebug --offline
# BUILD SUCCESSFUL
```

- 安装：旧安装包签名不一致，按任务说明先 `adb uninstall com.crossborder.procurement.android` 再 `adb install` 新 `app-debug.apk`，用 `customer1 / customer123` 登录后验证。后端 `10.0.2.2:8080` 正常。

### 4.2 实机切换与持久化验证

通过 `adb shell input tap/text` + `uiautomator dump` 驱动真实界面（非直接改 SharedPreferences），对四种模式逐一执行：

1. 从「我的」点击「语言」行；
2. 在弹窗中选择目标模式；
3. 断言界面立即变为目标语言、Activity 仍为 `MainActivity`、仍显示 `@customer1`、底部导航文案匹配；
4. 进入商品列表读取价格格式；
5. `am force-stop` 杀进程，再 `am start` 冷启动；
6. 断言仍停留在已登录的 `MainActivity`、首页/我的页/底部导航仍为目标语言，并检查 `shared_prefs/app_language.xml` 的 `mode`；
7. 最后切回「跟随系统」保持默认状态。

本次验证脚本共 44 项断言全部 PASS，关键记录：

| 模式 | 立即生效（我的页/底部导航） | 首页日期样例 | 商品价格样例 | `app_language.xml` | 杀进程后保持 |
| --- | --- | --- | --- | --- | --- |
| 中文 `zh-CN` | `中文`；需求/商品/拼单/报价/我的 | `2026年12月21日` | `USD 1.60` | `mode=zh-CN` | 仍为中文、仍在 `MainActivity`、登录态保留 |
| English `en` | `English`；Demands/Products/Group buys/Quotes/Profile | `21 Dec 2026` | `USD 1.60` | `mode=en` | 仍为英文、仍在 `MainActivity`、登录态保留 |
| Türkçe `tr` | `Türkçe`；Talepler/Ürünler/Ortak alım/Teklifler/Profil | `21 Ara 2026` | `USD 1,60` | `mode=tr` | 仍为土语、仍在 `MainActivity`、登录态保留 |
| 跟随系统 `system` | `Follow system (English)`；英文导航（模拟器系统语言 `en-US`） | `21 Dec 2026` | `USD 1.60` | `mode=system` | 仍为跟随系统、仍在 `MainActivity`、登录态保留 |

补充验证：

- **默认跟随系统**：安装后首次进入无 `app_language.xml` 写入时为系统语言（`en-US` → 英文）；选择跟随系统后值为 `Follow system (English)`。
- **重新登录**：每次退出登录后登录页即为当前语言，重新用 `customer1 / customer123` 登录后首页仍为该语言。
- **切换后当前页**：从 Profile 切换后自动重建并停留在 Profile 页，顶部未跳回 Demands；Fragment 与底部导航选中态保留。
- **日期/数字**：首页日期与商品列表价格随 locale 变化（见上表）。

### 4.3 1.3x 系统字体验证

- 设置 `adb shell settings put system font_scale 1.3`，冷启动后进入土耳其语「我的」页和语言弹窗：
  - `profile-tr-font-1.3x.png`：`Profil`、`Müşteri`、`İletişim`、`Profili düzenle`、`Çıkış yap`、`Dil / Türkçe` 均在卡片/按钮范围内完整显示；底部导航 `Talepler | Ürünler | Ortak alım | Teklifler | Profil` 五个标签都在各自 item 内（uiautomator 边界：`Ortak alım` x=469–610，容器 x=432–648）。
  - `language-dialog-tr-font-1.3x.png`：标题 `Dil`、四个选项（最长 `Sistemi takip et`）行宽 70–1010、行高 126px，完整单行/可换行显示；`İptal` 按钮边界 `[716,1480][947,1606]` 在屏幕内，无溢出。
- 另外在 1.3x 字体下把模式切到「跟随系统」实测：Profile 行值为 `Follow system (English)`，`languageValue` 边界高度由单行扩展到 `[430,963][916,1091]`（两行，`maxLines=2`），行高自适应、未裁切；验证后已恢复 `font_scale=1.0`。
- 首页淡紫卡片、导航栏、按钮样式在三种语言及 1.3x 下截图均保持原皮肤（见截图索引）。

## 5. 截图索引

目录：`deliverables/screenshots/android-i18n/`（全部 1080×2400，AVD `cb_api34`）。

| 文件 | 页面 / 内容 | 语言 / 字体 |
| --- | --- | --- |
| `profile-zh.png` | 我的（含「语言 / 中文」入口） | 中文，1.0x |
| `profile-en.png` | Profile（含 Language / English 入口） | English，1.0x |
| `profile-tr.png` | Profil（含 Dil / Türkçe 入口） | Türkçe，1.0x |
| `profile-system-en.png` | 我的：默认跟随系统 `Follow system (English)` | 跟随系统（en-US），1.0x |
| `language-dialog-zh.png` | 语言选择弹窗（跟随系统 / 中文 / English / Türkçe） | 中文，1.0x |
| `language-dialog-en.png` | Language 选择弹窗 | English，1.0x |
| `language-dialog-tr.png` | Dil 选择弹窗（Sistemi takip et / 中文 / English / Türkçe / İptal） | Türkçe，1.0x |
| `login-zh.png` | 登录页 | 中文，1.0x |
| `login-en.png` | 登录页 | English，1.0x |
| `login-tr.png` | 登录页 | Türkçe，1.0x |
| `home-zh.png` | 首页（Demands 首页，含日期/卡片/底部导航） | 中文，1.0x |
| `home-en.png` | 首页 | English，1.0x |
| `home-tr.png` | 首页 | Türkçe，1.0x |
| `new-demand-zh.png` | 新增需求（分步表单 Step 1） | 中文，1.0x |
| `new-demand-en.png` | 新增需求（分步表单 Step 1） | English，1.0x |
| `new-demand-tr.png` | 新增需求（分步表单 Step 1） | Türkçe，1.0x |
| `profile-tr-font-1.3x.png` | 我的页土耳其语长词 + 底部导航（1.3x 字体） | Türkçe，1.3x |
| `language-dialog-tr-font-1.3x.png` | 语言选择弹窗土耳其语长选项（1.3x 字体） | Türkçe，1.3x |

> 说明：截图中的商品名/需求名/客户名等业务数据来自后端演示库（如「电池」「土耳其 / 伊斯坦布尔」），不是 App 界面文案；界面标签、按钮、状态、日期/价格格式均由 App 三语 strings 与 locale 格式化生成。

## 6. 剩余风险

1. **后端返回的数据与未知错误消息**：产品/需求标题、描述、消息内容、客户名等业务数据由后端单语演示库提供，截图里仍可见中文数据；`ErrorText` 只对已知错误码映射三语，未识别错误码的 `message` 会原样透传。客户端已按当前语言发送 `Accept-Language`，但当前后端未按该头本地化；如需全链路三语数据，需要后端补多语言字段/消息。
2. **系统与第三方控件**：输入法、系统权限/分享等系统 UI 跟随系统语言，不随 App 内选择变化；AndroidX Material 自带文案（如密码显示切换的无障碍描述）由库资源与 App locale 共同决定，本次未逐一遍历所有系统控件的无障碍文本。
3. **系统「应用语言」设置与本 App 偏好的优先级**：因声明了 `localeConfig`，Android 13+ 系统设置页也能修改本 App 语言；本 App 以 `app_language.xml` 为准，冷启动会按 App 内选择应用，若用户在系统设置里另行修改，可能被 App 内旧偏好覆盖，需要在后续迭代决定是否双向同步。
4. **字体极端情况**：1.3x 字体已在 1080×2400 / 420dpi 模拟器验证重点页面（弹窗、我的、底部导航）不溢出；更高缩放（如 2.0x）或 OEM 加宽字体下土语长词仍可能触发 `languageValue` 两行上限截断或底部导航省略，建议后续用 `autoSizeText` 或进一步缩短长标签兜底。
5. **日期/数字为简化处理**：日期统一 24 小时制 `HH:mm`、未跟随系统 12/24 小时偏好；数量格式化未加千分位；货币仍为「币种代码 + 空格 + 数字」形式，未做币种符号/位置本地化。
6. **未验证 release 构建与真机**：本次按要求只验证 `assembleDebug` 与 API 34 模拟器；未构建签名 release，也未在实体机上验证各厂商 ROM 的字体/语言行为。

## 7. 变更文件清单

- 新增：
  - `android/app/src/main/java/com/crossborder/procurement/android/util/LanguageManager.java`
  - `android/app/src/main/res/xml/locales_config.xml`
  - `scripts/check-android-i18n.py`
  - `deliverables/screenshots/android-i18n/*.png`（18 张）
  - `docs/14-Android-多语言报告.md`（本报告）
- 修改：
  - `android/app/src/main/AndroidManifest.xml`
  - `android/app/src/main/java/com/crossborder/procurement/android/App.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/ProfileFragment.java`
  - `android/app/src/main/res/layout/fragment_profile.xml`
  - `android/app/src/main/res/values/strings.xml`
  - `android/app/src/main/res/values-zh/strings.xml`
  - `android/app/src/main/res/values-tr/strings.xml`
  - `android/app/src/main/java/com/crossborder/procurement/android/util/Fmt.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/data/ApiClient.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/DemandCreateActivity.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/QuoteActivity.java`

## 8. 复现命令

```powershell
# 文案/硬编码审计
python scripts\check-android-i18n.py

# 构建（worktree 内缓存目录）
$env:JAVA_HOME='D:\Software\Java\jdk-18.0.2.1'
$env:GRADLE_USER_HOME='<worktree>\.gradle-home'
$env:ANDROID_HOME='<default-workspace>\.android-sdk'
$env:ANDROID_USER_HOME='<worktree>\.android-home'
.\android\gradlew.bat -p android assembleDebug --offline

# 安装（旧签名不一致时先卸载）
adb uninstall com.crossborder.procurement.android
adb install android\app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.crossborder.procurement.android/.ui.LoginActivity

# 查看持久化模式（debug 包）
adb shell run-as com.crossborder.procurement.android cat shared_prefs/app_language.xml
```
