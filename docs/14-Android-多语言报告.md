# Android 应用内多语言（中文 / English / Türkçe）切换报告

- 分支：`qa4862741/android-i18n`（基于本地 `main` `2c602e3`，独立 worktree）
- 日期：2026-12-21
- 范围：仅 Android App（`android/`），未改动 `main`、其他 worktree、后端与主题 token
- 迭代记录：
  - 第一版：只在「我的 / Profile」提供语言入口，完成三语资源对齐、持久化、日期/数字本地化与基础验证。
  - 第二版：按 owner 要求把语言入口补到右上角——首页、登录页及需求/商品/报价等 14 个有顶栏页面统一放同一个语言按钮；Profile 语言入口保留；复用同一组弹窗与 `LanguageManager`。
  - 第三版（本报告当前状态）：按 owner 补充要求，**语言选择器自身（弹窗标题、四个选项、Profile 语言行标签与当前值）固定英文**，顶栏语言按钮固定英文缩写 `EN / ZH / TR`；其余页面文案继续按三语本地化。

## 1. 结论

- App 支持 **跟随系统 / 中文 / English / Türkçe** 四种语言模式（持久化值仍为 `system / zh-CN / en / tr`），切换立即生效、当前页面与登录态保留、杀进程重启保持。
- **语言选择器固定英文（不随 App 语言翻译）**：
  - 弹窗标题：`Language`
  - 四个选项固定顺序：`Follow system / English / Chinese / Turkish`
  - 「我的 / Profile」语言行：标签固定 `Language`；右侧当前值固定英文 `Follow system / English / Chinese / Turkish`
  - 右上角语言按钮：地球图标 + 当前语言英文缩写 `EN / ZH / TR`（随当前实际语言变化，不再显示「中」或土语文字）；无障碍描述为固定英文 `Language: Follow system / English / Chinese / Turkish`
- **其余页面文案照旧三语本地化**：首页欢迎语/日期、登录、注册、商品、报价、拼单、通知、需求/商品/报价详情、新增需求、跟进、附件、各类对话框与错误/toast 均保持中文/英文/土语三语资源，不固定为英文。
- 原有顶栏按钮（首页通知铃铛、注册页返回、新增需求返回、通知页「全部标为已读」、各详情页返回）保持可见、无遮挡；土耳其语长词与系统字体 1.3x 下重点页面不破版。
- 三套 `strings.xml`：**453 个三语共享翻译 key + 10 个固定英文 key（仅定义在基准 `values/`，所有 locale 回退英文）**；占位符一致，无硬编码中文/UI 文案。审计脚本已支持固定英文白名单，不误报缺 key。
- `assembleDebug` 构建通过；在 AVD `cb_api34` / `emulator-5554`（Android 14，API 34，system locale `en-US`）完成中文/英文/土语模式下打开弹窗、顶栏按钮 `ZH/EN/TR`、持久化与 1.3x 字体实机验证。
- 交付 **29 张截图**（全部 1080×2400），其中包含中文/英文/土语三种模式下的首页顶栏按钮和语言选择弹窗（标题与选项均为英文）。

## 2. 实现方式

### 2.1 依赖与系统能力

- 现有 `androidx.appcompat:appcompat:1.7.0` 已原生支持 `AppCompatDelegate.setApplicationLocales(LocaleListCompat)`（androidx.appcompat 1.6+），**无需升级依赖**。
- `android/app/src/main/res/xml/locales_config.xml` 声明 `en`、`zh-CN`、`tr`，`AndroidManifest.xml` 的 `<application>` 挂 `android:localeConfig="@xml/locales_config"`（`tools:targetApi="33"`），供 Android 13+ 识别三语并供 AppCompat 调用框架 `LocaleManager`。
- `AndroidManifest.xml` 注册 AppCompat 的 `AppLocalesMetadataHolderService` 并设置 `autoStoreLocales=true`，作为 API 24–32 的第二层持久化。

### 2.2 语言管理：`util/LanguageManager.java`

| 模式 | 存储值 | 传给 AppCompat 的 locale tag | 弹窗/Profile 英文名 | 顶栏短代码 |
| --- | --- | --- | --- | --- |
| 跟随系统（默认） | `system` | `LocaleListCompat.getEmptyLocaleList()` | `Follow system` | 当前实际语言代码 |
| English | `en` | `forLanguageTags("en")` | `English` | `EN` |
| 中文 | `zh-CN` | `forLanguageTags("zh-CN")` | `Chinese` | `ZH` |
| Türkçe | `tr` | `forLanguageTags("tr")` | `Turkish` | `TR` |

- `MODES = {system, en, zh-CN, tr}`，与弹窗选项顺序 `Follow system / English / Chinese / Turkish` 一一对应。
- `modeLabel(context, mode)` 与 `currentLabel(context)` 返回固定英文名（读取仅存在于基准 `values` 的 `language_option_*`，所有 locale 自动回退英文），不再随界面语言变化。
- `shortCode(context)` 依据 `effectiveLocale()` 返回固定英文缩写 `EN / ZH / TR`（`language_short_en/zh/tr`；中文模式由此前的 `中` 改为 `ZH`）。
- **持久化**：独立 `SharedPreferences`（`app_language.xml`，key `mode`），`commit()` 同步落盘。
- **启动恢复**：`App.onCreate()` 最先调用 `LanguageManager.init(this)`，在首个 Activity 创建前应用已存模式。
- **立即生效**：`setMode()` 落盘后调用 `AppCompatDelegate.setApplicationLocales(...)`，当前 `AppCompatActivity` 重建并按新语言刷新。
- **跟随系统**：无持久化记录时默认 `system`；`effectiveLocale()` 将系统语言映射到支持三语（zh→zh-CN，tr→tr，其余回落英文，与 base `values` 一致）。

### 2.3 统一选择弹窗：`ui/LanguageDialog.java`

- Profile 语言行与所有右上角语言按钮共用 `LanguageDialog.show(context)`：
  - 标题固定 `@string/language_picker_title` = `Language`；
  - 四个选项固定英文：`Follow system / English / Chinese / Turkish`（`@string/language_option_*`，不随 locale 翻译）；
  - 当前模式预选；点选后先 `dialog.dismiss()`，若与当前模式不同则调用 `LanguageManager.setMode(context, mode)`；
  - 取消按钮仍使用 `@string/cancel`，跟随 App 当前语言（标题与四个选项之外的语言弹窗行为不变）。

### 2.4 右上角语言按钮：`ui/LanguageButton.java`

- 自定义 `LinearLayout` 组件，纯 XML 放置，无需在各 Activity/Fragment 重复写点击逻辑：
  - 内容：16dp 地球图标（`drawable/ic_language.xml`）+ 固定英文缩写 `EN / ZH / TR`（12sp 加粗，`home_accent_dark`）；
  - 外观：`@drawable/bg_home_pill` 白底细边胶囊，与现有首页通知按钮/搜索胶囊同皮肤；前景水波纹点击反馈；
  - 可点区域：`minWidth=minHeight=48dp`，所有放置高度 `@dimen/touch_min`（实测 126px = 48dp，宽度 136–156px）；
  - 无障碍：`contentDescription` 固定英文 `Language: %1$s`（值来自 `currentLabel()`：`Language: Follow system / English / Chinese / Turkish`）；
  - 点击调用 `LanguageDialog.show(getContext())`；`onAttachedToWindow` / `onConfigurationChanged` 刷新代码与描述，语言切换重建后自动更新。
- 未新增/修改主题 token，`themes.xml` / `colors.xml` / `dimens.xml` / 首页淡紫背景与卡片样式保持原样。

### 2.5 顶栏放置位置（共 14 处，保持原按钮不挤压）

| 页面 / 布局 | 放置方式 | 原按钮 / 标题保护 |
| --- | --- | --- |
| 首页 `fragment_demand_list.xml` | 放在右侧通知铃铛**左边**，`marginEnd=8dp` | 通知铃铛仍在最右且位置不变；左侧 RiPick/日期 `layout_weight=1` |
| 登录 `activity_login.xml` | 根改为 `FrameLayout`，按钮 `top\|end` 悬浮，上/右 12dp/16dp | 不遮挡居中品牌区 |
| 注册 `activity_register.xml` | 追加在返回+标题行末尾 | 返回按钮、标题/副标题列 `weight=1` |
| 新增需求 `activity_demand_create.xml` | 追加在返回按钮+标题行末尾 | 返回按钮与标题列不变 |
| 商品列表 `fragment_product_list.xml` | 标题/副标题纵向列 `weight=1` + 右侧按钮 | 标题/副标题可换行，搜索框与分类 chips 不变 |
| 报价列表 `fragment_quotes.xml` | 标题/副标题列 `weight=1` + 右侧按钮 | 同上 |
| 拼单列表 `fragment_group_list.xml` | 标题/副标题列 `weight=1` + 右侧按钮 | 状态 Spinner 保留在下方独立一行 |
| 通知 `fragment_notifications.xml` | 标题/副标题 + 右侧按钮一行；「全部标为已读」移到下一行右对齐 | 土语长词不被挤压/遮挡 |
| 需求详情 `activity_demand_detail.xml` | 外层横向 LinearLayout：`MaterialToolbar(weight=1)` + 按钮 `marginEnd=12dp` | 返回图标、标题由 Toolbar 在剩余宽度内布局 |
| 商品详情 `activity_product_detail.xml` | 同上 | 同上 |
| 报价详情 `activity_quote.xml` | 同上 | 同上 |
| 拼单详情 `activity_group_detail.xml` | 同上 | 同上 |
| 跟进 `activity_follow_up.xml` | 同上 | 同上 |
| 附件预览 `activity_attachment.xml` | 同上 | 同上 |

> 「我的 / Profile」页保留「语言」行入口（`languageRow` / `languageValue`），标签与当前值按第三版要求固定英文，未额外加顶栏按钮。

### 2.6 登录态、当前页面与主题

- 登录态保存在 `crossborder_session`，语言偏好保存在 `app_language`，互不影响；切换语言不触碰 token/user/customer。
- 切换后 `MainActivity` 重建并恢复当前 Fragment 与底部导航选中态：在 Home/Products/Profile 切换仍停留原 Tab；详情页与新增需求页由 AppCompat 重建并保持原页面。
- 退出登录只清 `crossborder_session`，语言偏好保留；登录页右上角按钮可直接切换语言。
- 未修改主题、皮肤 token 与既有 Activity 业务逻辑。

### 2.7 日期 / 数字格式随 locale 变化

- `util/Fmt.java` 按 `LanguageManager.effectiveLocale()` 每次格式化：
  - 日期：中文 `yyyy年M月d日 HH:mm` / `yyyy年M月d日`；英文 `d MMM yyyy HH:mm`；土语 `d MMM yyyy HH:mm`（月份缩写 `Dec` / `Ara`）。
  - 金额：`String.format(effectiveLocale, "%,.2f", ...)`：英文/中文 `USD 1.60`，土语 `USD 1,60`。
- `ApiClient` 的 `Accept-Language` 跟随 `effectiveLocale().toLanguageTag()`（后端当前未使用该头，见剩余风险）。

### 2.8 固定英文资源与硬编码清理

- 语言选择器固定英文的 10 个 key **只定义在基准 `values/strings.xml`**（`values-zh` / `values-tr` 不重复定义，依靠 Android 资源回退保证任何 locale 都显示英文）：
  - `language_picker_title` = `Language`
  - `language_row_label` = `Language`
  - `language_option_follow_system` = `Follow system`
  - `language_option_en` = `English`
  - `language_option_zh` = `Chinese`
  - `language_option_tr` = `Turkish`
  - `language_short_en` = `EN`、`language_short_zh` = `ZH`、`language_short_tr` = `TR`
  - `language_button_desc` = `Language: %1$s`
- 第一版/第二版遗留的语言本名/跟随系统本地化 key（`language`、`language_note`、`language_follow_system`、`language_follow_system_with`、`language_zh/en/tr`）已移除，避免误用为可翻译文案。
- `DemandCreateActivity` 复核页 `"No Brand"` / `"pcs"` 保持走 `R.string.no_brand` / `R.string.unit_pcs`；`QuoteActivity` 费用匹配中文关键词保持 Unicode 转义（非 UI 文案）。
- `LanguageButton`、`LanguageDialog`、`ProfileFragment` 全部走 `R.string`；Java 源码无原始中文字符。
- 布局仅剩 `activity_demand_create.xml` 步骤序号 `01`–`04` 为数字字面量（几何标记，非文案，审计显式允许）。

## 3. 三语 key 核对结果

审计脚本：`scripts/check-android-i18n.py`（仅用 Python 标准库），已加入固定英文 key 白名单逻辑：

- `FIXED_ENGLISH_KEYS` 中的 10 个 key 只允许出现在基准 `values/`；允许在 `values-zh` / `values-tr` 缺失（回退英文），不计为缺 key；若被翻译到 zh/tr 则报错，防止固定英文被意外本地化。
- 引用解析检查对固定英文 key 只要求存在于 `values/`。
- 其余 453 个翻译 key 仍要求三语 key 集合一致、占位符一致、无未翻译残留、无硬编码 UI。

运行命令与输出：

```powershell
python scripts\check-android-i18n.py
```

```text
locale en (values): 463 keys
locale zh (values-zh): 453 keys
locale tr (values-tr): 453 keys
PASS fixed-English keys live only in base values/: language_button_desc, language_option_en, language_option_follow_system, language_option_tr, language_option_zh, language_picker_title, language_row_label, language_short_en, language_short_tr, language_short_zh
PASS 453 translated keys are shared across en/zh/tr
PASS zh key set matches en apart from fixed-English fallbacks (453 keys)
PASS tr key set matches en apart from fixed-English fallbacks (453 keys)
PASS format placeholders identical across locales
PASS no unexpected untranslated values identical to English
PASS no stray Chinese in en/tr string values
PASS no hardcoded layout text/hint/contentDescription
PASS no raw Chinese characters in Java sources
PASS no hardcoded Java setText/title/message/toast literals
PASS all 367 referenced string keys resolve in all locales
---
RESULT: all i18n checks passed
```

核对项：

1. **key 集合**：三语共享翻译 key 各 453 个；基准 `values/` 额外包含 10 个固定英文 key（共 463 个）。双向差集（扣除固定英文白名单）为空。
2. **固定英文 key 防误报/防误译**：10 个固定英文 key 只存在于基准 `values/`；审计确认未被复制翻译到 zh/tr，也不会被报成缺 key。
3. **占位符一致**：`%1$s` / `%2$d` 等格式占位符三语完全一致。
4. **无未翻译残留**：除白名单（`RiPick`、`SKU`、`MOQ`、`Model`、纯格式串、`+90`、邮箱示例等）外，中文/土语没有值与英文完全相同。
5. **无硬编码 UI**：布局无字面 `text/hint/contentDescription`（步骤数字除外）；Java 无原始汉字，无 `setText/setTitle/setMessage/Toast/按钮` 等字面文案（`"-"`、`"@"` 等符号占位除外）。
6. **引用可解析**：布局/菜单/Java 引用的 367 个 `@string` / `R.string` key 全部可解析（固定英文 key 从 base 回退）。

## 4. 构建与实机验证

### 4.1 环境与构建

- Worktree：`C:\Users\Administrator\orca\workspaces\crossborder-procurement\android-i18n`
- JDK：`D:\Software\Java\jdk-18.0.2.1`；Android SDK：`C:\Users\Administrator\Documents\deepseek-harness\default-workspace\.android-sdk`
- Gradle 使用 worktree 内 `.gradle-home`；`ANDROID_USER_HOME` 指向 worktree 内 `.android-home`；`local.properties` 指向上述 SDK。
- 构建结果：

```powershell
.\android\gradlew.bat -p android assembleDebug --offline
# BUILD SUCCESSFUL
```

- 安装：`adb install -r android/app/build/outputs/apk/debug/app-debug.apk` 成功，登录 `customer1 / customer123`（后端 `10.0.2.2:8080`）。

### 4.2 第三版实机验证（固定英文选择器）

通过 `adb shell input tap/text` + `uiautomator dump` 真实点击界面控件，共有 **193 项断言 PASS**（常规流程 + 1.3x 收尾），覆盖：

| 验证点 | 中文模式 | 英文模式 | 土语模式 |
| --- | --- | --- | --- |
| 弹窗标题（uiautomator `alertTitle`） | `Language` | `Language` | `Language` |
| 四个选项 | `Follow system / English / Chinese / Turkish` | 同左 | 同左 |
| Profile 语言行标签 | `Language` | `Language` | `Language` |
| Profile 语言行当前值 | `Chinese` | `English` | `Turkish`（跟随系统为 `Follow system`） |
| 顶栏语言按钮文字 | `ZH` | `EN` | `TR` |
| 顶栏按钮无障碍描述 | `Language: Chinese` | `Language: English` | `Language: Turkish` |
| 其余页面文案（本地化未固定） | 早上好 / 登录 / 商品 / 提交需求 / 编辑资料 | Good morning / Sign in / Products / New demand / Edit profile | Günaydın / Giriş yap / Ürünler / Yeni talep / Profili düzenle |

- **登录页右上角按钮**：中文 → English → Türkçe 各切一次，均停留 `LoginActivity`，登录按钮/输入框文案立即变为目标语言，按钮代码/描述为 `ZH/Language: Chinese`、`EN/Language: English`、`TR/Language: Turkish`；弹窗标题/选项始终为固定英文。
- **首页右上角按钮**：Türkçe → 中文 → English 切换，首页立即刷新（`早上好` / `Good morning`），顶栏按钮 `TR/ZH/EN`，通知铃铛未移动/未遮挡；分别在三种模式下从首页按钮打开弹窗并截图，标题/选项均为英文。选 Türkçe 后 `am force-stop` 冷启动仍保持土耳其语、顶栏 `TR`、`mode=tr`、仍在 `MainActivity` 且登录态保留。
- **商品列表**：English → Türkçe → 中文，原地重建并停留商品页，页面标题/搜索提示/价格为对应语言（`USD 1,60` / `USD 1.60`），顶栏按钮 `EN/TR/ZH`。
- **需求详情**：中文 → Türkçe，仍停留 `DemandDetailActivity`，Toolbar 标题与按钮刷新为 `Talep detayı` / `TR`，不重叠。
- **新增需求**：Türkçe → 中文 → English，仍停留 `DemandCreateActivity`，标题/按钮刷新，返回按钮不被遮挡。
- **Profile 语言行**：三语弹窗标题/选项固定英文；行标签固定 `Language`，当前值分别为 `Chinese` / `English` / `Turkish`；周围「编辑资料/退出登录」等保持三语本地化。选择跟随系统后行值固定 `Follow system`，顶栏按钮 `EN`（模拟器系统 `en-US`）。
- **1.3x 字体**：土耳其语首页/商品/需求详情/我的/语言弹窗全部验证；弹窗标题/选项仍为英文，Profile 行 `Language / Turkish`；顶栏按钮 `TR` 与通知铃铛/标题/搜索框均不重叠；验证后已恢复 `font_scale=1.0` 并切回默认跟随系统。

**顶栏按钮位置/尺寸实测（uiautomator bounds）**：

| 页面 | 语言按钮 bounds（px） | 关键对照（无重叠/未遮挡） |
| --- | --- | --- |
| 首页（tr / zh / en） | `[736,160][880,286]` / `[734,160][880,286]` / `[736,160][880,286]` | 通知铃铛 `[901,160][1027,286]` 不变；144–146×126px |
| 登录（zh / en / tr） | `[892,160][1038,286]` / `[894,160][1038,286]` / `[894,160][1038,286]` | 品牌 `RiPick` `[435,454][645,556]` 不重叠 |
| 商品列表（en / tr / zh） | `[883,196][1027,322]` / `[883,175][1027,301]` / `[881,181][1027,307]` | 标题/副标题列 `weight=1`，不重叠 |
| 需求详情（zh / tr / tr @1.3x） | `[902,138][1048,264]` / `[904,138][1048,264]` / `[892,138][1048,264]` | 工具栏标题 tr@1.3x `[157,157][507,245]`，不重叠 |
| 新增需求（tr / zh / en） | `[883,180][1027,306]` / `[881,190][1027,316]` / `[883,180][1027,306]` | 返回按钮与标题不重叠 |
| 首页 / 商品 1.3x 土语 | `[724,160][880,286]` / `[871,212][1027,338]` | 通知 `[901,160][1027,286]`；搜索框 `[163,423][890,560]` 不重叠 |
| 第二版已实测的注册/通知/报价/拼单/商品详情/拼单详情/跟进/附件 | 约 `[862–912,138–220][1006–1048,264–346]`，均 ≥48dp | 共享同一 `LanguageButton` 与顶栏约束；本轮按钮代码更新为 `EN/ZH/TR` 后仍由同一组件渲染 |

### 4.3 1.3x 系统字体验证

- `home-tr-font-1.3x.png`：土耳其语首页顶栏按钮 `[724,160][880,286]` = 156×126px（≥48dp），显示 `TR`；通知铃铛 `[901,160][1027,286]` 未移动/未遮挡。
- `products-tr-font-1.3x.png`：商品页标题/副标题换行，语言按钮 `[871,212][1027,338]` 与搜索框 `[163,423][890,560]` 不重叠，显示 `TR`。
- `demand-detail-tr-font-1.3x.png`：Toolbar 标题 `Talep detayı` `[157,157][507,245]` 与按钮 `[892,138][1048,264]` 不重叠，显示 `TR`。
- `profile-tr-font-1.3x.png`：`Profil`、`Müşteri`、`İletişim`、`Profili düzenle`、`Çıkış yap` 等土语长词完整显示；语言行标签固定 `Language`、值固定 `Turkish`；底部导航 `Talepler | Ürünler | Ortak alım | Teklifler | Profil` 五个标签都在各自 item 内。
- `language-dialog-tr-font-1.3x.png`：土语模式下弹窗标题固定 `Language`，四个选项固定 `Follow system / English / Chinese / Turkish`；行宽 70–1010、行高 126px，`İptal` 边界 `[716,1480][947,1606]` 在屏幕内。
- 登录页/注册页 1.3x 土语按键与品牌/标题不重叠（第二版已验证；本轮按钮宽度随 `TR` 保持一致）。

## 5. 截图索引

目录：`deliverables/screenshots/android-i18n/`（全部 1080×2400，AVD `cb_api34`，共 29 张）。

| 文件 | 页面 / 内容 | 语言 / 字体 |
| --- | --- | --- |
| `home-zh.png` | 首页：顶栏按钮 `ZH` + 通知铃铛，页面中文 | 中文，1.0x |
| `home-en.png` | 首页：顶栏按钮 `EN` + 通知铃铛，页面英文 | English，1.0x |
| `home-tr.png` | 首页：顶栏按钮 `TR` + 通知铃铛，页面土语 | Türkçe，1.0x |
| `home-language-dialog-zh.png` | **中文模式**下从首页打开语言弹窗：标题 `Language`、选项固定英文 | 中文，1.0x |
| `home-language-dialog-en.png` | **英文模式**下从首页打开语言弹窗：标题 `Language`、选项固定英文 | English，1.0x |
| `home-language-dialog-tr.png` | **土语模式**下从首页打开语言弹窗：标题 `Language`、选项固定英文 | Türkçe，1.0x |
| `login-zh.png` | 登录页：右上角 `ZH`，页面中文 | 中文，1.0x |
| `login-en.png` | 登录页：右上角 `EN`，页面英文 | English，1.0x |
| `login-tr.png` | 登录页：右上角 `TR`，页面土语 | Türkçe，1.0x |
| `profile-zh.png` | 我的：语言行标签 `Language` / 值 `Chinese`，页面中文 | 中文，1.0x |
| `profile-en.png` | Profile：语言行标签 `Language` / 值 `English`，页面英文 | English，1.0x |
| `profile-tr.png` | Profil：语言行标签 `Language` / 值 `Turkish`，页面土语 | Türkçe，1.0x |
| `profile-system-en.png` | 我的：跟随系统，语言行 `Language` / `Follow system` | 跟随系统（en-US），1.0x |
| `language-dialog-zh.png` | Profile 语言行弹窗：标题/选项固定英文（页面中文） | 中文，1.0x |
| `language-dialog-en.png` | Profile 语言行弹窗：标题/选项固定英文 | English，1.0x |
| `language-dialog-tr.png` | Profile 语言行弹窗：标题/选项固定英文（页面土语） | Türkçe，1.0x |
| `products-zh.png` | 商品列表：顶栏 `ZH`，页面中文 | 中文，1.0x |
| `products-en.png` | 商品列表：顶栏 `EN`，页面英文 | English，1.0x |
| `products-tr.png` | 商品列表：顶栏 `TR`，页面土语（`USD 1,60`） | Türkçe，1.0x |
| `demand-detail-zh.png` | 需求详情：Toolbar 按钮 `ZH`，页面中文 | 中文，1.0x |
| `demand-detail-tr.png` | 需求详情：Toolbar 按钮 `TR`，页面土语（原地切换后） | Türkçe，1.0x |
| `new-demand-zh.png` | 新增需求：返回 + 标题 + 右上角 `ZH` | 中文，1.0x |
| `new-demand-en.png` | 新增需求：右上角 `EN` | English，1.0x |
| `new-demand-tr.png` | 新增需求：右上角 `TR` | Türkçe，1.0x |
| `home-tr-font-1.3x.png` | 首页顶栏（`TR` + 通知铃铛）1.3x | Türkçe，1.3x |
| `products-tr-font-1.3x.png` | 商品列表顶栏 1.3x | Türkçe，1.3x |
| `demand-detail-tr-font-1.3x.png` | 需求详情 Toolbar 1.3x | Türkçe，1.3x |
| `profile-tr-font-1.3x.png` | 我的页（语言行 `Language / Turkish`）+ 底部导航 1.3x | Türkçe，1.3x |
| `language-dialog-tr-font-1.3x.png` | 语言选择弹窗 1.3x（标题/选项固定英文） | Türkçe，1.3x |

> 说明：截图中的商品名/需求名/客户名等业务数据来自后端演示库（如「电池」「Anadolu 采购负责人」），不是 App 界面文案；界面标签、按钮、状态、日期/价格格式均由 App 三语 strings 与 locale 格式化生成。语言选择器自身的固定英文（标题/选项/Profile 行/顶栏缩写）按需求不随语言变化。

## 6. 剩余风险

1. **后端返回的数据与未知错误消息**：产品/需求标题、描述、消息内容、客户名等业务数据由后端单语演示库提供，截图里仍可见中文数据；`ErrorText` 只对已知错误码映射三语，未识别错误码的 `message` 会原样透传。客户端已按当前语言发送 `Accept-Language`，当前后端未按该头本地化；全链路三语需要后端补多语言字段/消息。
2. **固定英文范围**：按 owner 要求仅语言选择器（弹窗标题、四个选项、Profile 语言行标签/值、顶栏按钮及无障碍描述）固定英文；语言弹窗的「取消」按钮仍跟随 App 当前语言，其余页面文案全部保持三语本地化。若后续希望弹窗取消也固定英文，需要再调整。
3. **系统与第三方控件**：输入法、系统权限/分享等系统 UI 跟随系统语言，不随 App 内选择变化；AndroidX Material 自带文案由库资源与 App locale 共同决定，本次未逐一遍历所有系统控件的无障碍文本。
4. **系统「应用语言」设置与本 App 偏好的优先级**：因声明了 `localeConfig`，Android 13+ 系统设置页也能修改本 App 语言；本 App 以 `app_language.xml` 为准，冷启动会按 App 内选择应用，若用户在系统设置里另行修改，可能被 App 内旧偏好覆盖，后续需决定是否双向同步。
5. **顶栏按钮与更长语言**：已按当前三语（含土耳其语）在 1.0x/1.3x 验证无重叠；若未来新增更长语言或系统字体 ≥2.0x，Toolbar 标题可能被截断、顶栏按钮可能挤占标题空间，需要再复审或为标题配置 `autoSizeText`。
6. **日期/数字为简化处理**：日期统一 24 小时制 `HH:mm`、未跟随系统 12/24 小时偏好；数量未加千分位；货币仍为「币种代码 + 空格 + 数字」，未做币种符号/位置本地化。
7. **验证覆盖**：14 个顶栏按钮均做过运行时存在/尺寸/无重叠检查；本轮重点实测登录、首页、商品、需求详情、新增需求、Profile 行与弹窗；1.3x 字体覆盖土语首页、商品、需求详情、我的与弹窗。未构建签名 release、未在实体机验证各厂商 ROM 字体/语言行为。
8. **通知页布局**：为避免土语长词在顶栏挤压，通知页「全部标为已读」位于标题行下方右对齐（第二版调整，功能未变）。

## 7. 变更文件清单

- 新增：
  - `android/app/src/main/java/com/crossborder/procurement/android/util/LanguageManager.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/LanguageDialog.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/LanguageButton.java`
  - `android/app/src/main/res/xml/locales_config.xml`
  - `android/app/src/main/res/drawable/ic_language.xml`
  - `scripts/check-android-i18n.py`
  - `deliverables/screenshots/android-i18n/*.png`（29 张）
  - `docs/14-Android-多语言报告.md`（本报告）
- 修改：
  - `android/app/src/main/AndroidManifest.xml`
  - `android/app/src/main/java/com/crossborder/procurement/android/App.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/ProfileFragment.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/util/Fmt.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/data/ApiClient.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/DemandCreateActivity.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/QuoteActivity.java`
  - `android/app/src/main/res/values/strings.xml`
  - `android/app/src/main/res/values-zh/strings.xml`
  - `android/app/src/main/res/values-tr/strings.xml`
  - 布局：`fragment_profile.xml`、`fragment_demand_list.xml`、`fragment_product_list.xml`、`fragment_quotes.xml`、`fragment_group_list.xml`、`fragment_notifications.xml`、`activity_login.xml`、`activity_register.xml`、`activity_demand_create.xml`、`activity_demand_detail.xml`、`activity_product_detail.xml`、`activity_quote.xml`、`activity_group_detail.xml`、`activity_follow_up.xml`、`activity_attachment.xml`

## 8. 复现命令

```powershell
# 文案/硬编码审计（含固定英文 key 白名单）
python scripts\check-android-i18n.py

# 构建（worktree 内缓存目录）
$env:JAVA_HOME='D:\Software\Java\jdk-18.0.2.1'
$env:GRADLE_USER_HOME='<worktree>\.gradle-home'
$env:ANDROID_HOME='<default-workspace>\.android-sdk'
$env:ANDROID_USER_HOME='<worktree>\.android-home'
.\android\gradlew.bat -p android assembleDebug --offline

# 安装
adb install -r android\app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.crossborder.procurement.android/.ui.LoginActivity

# 查看持久化模式（debug 包）
adb shell run-as com.crossborder.procurement.android cat shared_prefs/app_language.xml
```
