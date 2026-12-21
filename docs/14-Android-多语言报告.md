# Android 应用内多语言（中文 / English / Türkçe）切换报告

- 分支：`qa4862741/android-i18n`（基于本地 `main` `2c602e3`，独立 worktree）
- 日期：2026-12-21
- 范围：仅 Android App（`android/`），未改动 `main`、其他 worktree、后端与主题 token
- 迭代记录：
  - 第一版：只在「我的 / Profile」提供语言入口，完成三语资源对齐、持久化、日期/数字本地化与基础验证。
  - 第二版（本报告当前状态）：按 owner 要求把语言入口补到**右上角**——首页、登录页及需求/商品/报价等所有有顶栏的页面统一放同一个语言按钮；Profile 语言入口保留；复用同一组弹窗与 `LanguageManager`。

## 1. 结论

- App 支持 **跟随系统 / 中文 / English / Türkçe** 四种语言模式；入口包括：
  - **右上角语言按钮（14 个有顶栏页面统一）**：显示地球图标 + 当前语言代码（`中 / EN / TR`），可点区域 ≥ 48dp，点击弹出同一组选项；
  - **「我的 / Profile」语言行（保留）**：显示当前语言全名，点击弹出同一组选项。
- 选定后立即生效并刷新当前页面；杀进程冷启动后保持上次语言；登录态不受影响。
- 原有顶栏按钮（首页通知铃铛、注册页返回、新增需求返回、通知页「全部标为已读」、各详情页返回）均保持可见、无遮挡；土耳其语长词与系统字体 1.3x 下重点页面不破版。
- 三套 `strings.xml` 各 **464** 个 key，key 集合、占位符完全一致；未发现硬编码中文或遗留硬编码 UI 文案。
- `assembleDebug` 构建通过；在 AVD `cb_api34` / `emulator-5554`（Android 14，API 34，system locale `en-US`）完成右侧按钮实机切换与 1.3x 字体验证。
- 交付 **28 张截图**（全部 1080×2400）：中/英/土核心页面 + 顶部按钮切换后的首页/登录/商品/需求详情 + 跟随系统 + 1.3x 字体。

## 2. 实现方式

### 2.1 依赖与系统能力

- 现有 `androidx.appcompat:appcompat:1.7.0` 已原生支持 `AppCompatDelegate.setApplicationLocales(LocaleListCompat)`（androidx.appcompat 1.6+），**无需升级依赖**。
- `android/app/src/main/res/xml/locales_config.xml` 声明 `en`、`zh-CN`、`tr`，`AndroidManifest.xml` 的 `<application>` 挂 `android:localeConfig="@xml/locales_config"`（`tools:targetApi="33"`），供 Android 13+ 识别三语并供 AppCompat 调用框架 `LocaleManager`。
- `AndroidManifest.xml` 注册 AppCompat 的 `AppLocalesMetadataHolderService` 并设置 `autoStoreLocales=true`，作为 API 24–32 的第二层持久化。

### 2.2 语言管理：`util/LanguageManager.java`

| 模式 | 存储值 | 传给 AppCompat 的 locale tag | 顶栏代码 |
| --- | --- | --- | --- |
| 跟随系统（默认） | `system` | `LocaleListCompat.getEmptyLocaleList()` | 当前实际语言的代码 |
| 中文 | `zh-CN` | `forLanguageTags("zh-CN")` | `中` |
| English | `en` | `forLanguageTags("en")` | `EN` |
| Türkçe | `tr` | `forLanguageTags("tr")` | `TR` |

- **持久化**：写入独立 `SharedPreferences`（`app_language.xml`，key `mode`），使用 `commit()` 同步落盘，防止切换后立即杀进程丢选择。
- **启动恢复**：`App.onCreate()` 最先调用 `LanguageManager.init(this)`，在首个 Activity 创建前应用已存模式。
- **立即生效**：`setMode()` 落盘后调用 `AppCompatDelegate.setApplicationLocales(...)`，当前 `AppCompatActivity` 重建并按新语言刷新；当前页面与登录态保留。
- **跟随系统**：无持久化记录时默认 `system`；`effectiveLocale()` 将系统语言映射到支持三语（zh→zh-CN，tr→tr，其余回落英文，与 base `values` 一致）。
- **顶栏短代码**：`shortCode(context)` 依据 `effectiveLocale()` 返回 `中 / EN / TR`（资源 key：`language_short_zh/en/tr`）。

### 2.3 统一选择弹窗：`ui/LanguageDialog.java`

- Profile 语言行与所有右上角语言按钮共用 `LanguageDialog.show(context)`：
  - `AlertDialog` 单选列表，顺序固定：**跟随系统 / 中文 / English / Türkçe**（「跟随系统」按当前语言翻译，中文/English/Türkçe 为语言本名）；
  - 当前模式预选；点选后先 `dialog.dismiss()`，若与当前模式不同则调用 `LanguageManager.setMode(context, mode)`；
  - 取消按钮 `@string/cancel`。
- `ProfileFragment` 改为直接调用 `LanguageDialog.show(requireContext())`，删除重复弹窗代码。

### 2.4 右上角语言按钮：`ui/LanguageButton.java`

- 自定义 `LinearLayout` 组件，纯 XML 即可放入任意顶栏，无需在各 Activity/Fragment 重复写点击逻辑：
  - 内容：16dp 地球图标（新增 `drawable/ic_language.xml`）+ 当前语言代码 `中/EN/TR`（12sp 加粗，`home_accent_dark`）；
  - 外观：`@drawable/bg_home_pill` 白底细边胶囊，与现有首页通知按钮/搜索胶囊同皮肤；前景水波纹点击反馈；
  - 可点区域：`minWidth=minHeight=48dp`，所有放置高度为 `@dimen/touch_min`（实测 126px = 48dp，宽度 136–156px）；
  - 无障碍：`contentDescription` 使用新增 `language_button_desc`（如 `Language: English` / `语言：中文` / `Dil: Türkçe`；跟随系统显示 `Follow system (English)` 等完整值）；
  - 点击调用 `LanguageDialog.show(getContext())`；在 `onAttachedToWindow` / `onConfigurationChanged` 刷新代码与描述，语言切换重建后自动更新。
- 未新增任何主题 token，未改动 `themes.xml` / `colors.xml` / `dimens.xml` / 首页淡紫背景与卡片样式。

### 2.5 顶栏放置位置（共 14 处，逐页适配，避免挤压原按钮）

| 页面 / 布局 | 放置方式 | 原按钮 / 标题保护 |
| --- | --- | --- |
| 首页 `fragment_demand_list.xml` | 放在右侧通知铃铛**左边**，`marginEnd=8dp` | 通知铃铛仍在最右且位置不变；左侧 RiPick/日期 `layout_weight=1` 自适应 |
| 登录 `activity_login.xml` | 根改为 `FrameLayout`，按钮 `top\|end` 悬浮，上/右 12dp/16dp | 不遮挡居中品牌区（RiPick 标题 x=435–645，按钮 x=894–1038） |
| 注册 `activity_register.xml` | 追加在返回+标题行末尾 | 返回按钮、标题/副标题列保持 `weight=1`，1.3x 土语标题不重叠 |
| 新增需求 `activity_demand_create.xml` | 追加在返回按钮+标题行末尾 | 返回按钮与标题列不变，按钮与标题间距 21px+ |
| 商品列表 `fragment_product_list.xml` | 标题/副标题纵向列 `weight=1` + 右侧按钮 | 标题/副标题可换行，搜索框与分类 chips 不变 |
| 报价列表 `fragment_quotes.xml` | 标题/副标题列 `weight=1` + 右侧按钮 | 同上 |
| 拼单列表 `fragment_group_list.xml` | 标题/副标题列 `weight=1` + 右侧按钮 | 状态 Spinner 保留在下方独立一行 |
| 通知 `fragment_notifications.xml` | 标题/副标题 + 右侧按钮一行；「全部标为已读」移到下一行右对齐 | 土语长词「Tümünü okundu işaretle」不被挤压/遮挡 |
| 需求详情 `activity_demand_detail.xml` | 外层横向 LinearLayout：`MaterialToolbar(weight=1)` + 按钮 `marginEnd=12dp` | 返回导航图标、标题由 Toolbar 在剩余宽度内布局，不重叠 |
| 商品详情 `activity_product_detail.xml` | 同上 | 同上 |
| 报价详情 `activity_quote.xml` | 同上 | 同上 |
| 拼单详情 `activity_group_detail.xml` | 同上 | 同上 |
| 跟进 `activity_follow_up.xml` | 同上 | 同上 |
| 附件预览 `activity_attachment.xml` | 同上 | 同上 |

> 「我的 / Profile」页保留第一版的「语言 / Language」行入口（`languageRow` / `languageValue`），不再额外加顶栏按钮。

### 2.6 登录态、当前页面与主题

- 登录态保存在 `crossborder_session`，语言偏好保存在 `app_language`，互不影响；切换语言不触碰 token/user/customer。
- 切换后 `MainActivity` 由系统重建并恢复当前 Fragment 与底部导航选中态：在 Home 切换仍停留 Home、在 Products 切换仍停留 Products、在 Profile 切换仍停留 Profile；详情页/新增需求页由 AppCompat 直接重建并保持在原页面。
- 退出登录只清 `crossborder_session`，语言偏好保留；登录页右上角按钮也可直接切换语言。
- 未修改主题、皮肤 token 与既有 Activity 业务逻辑。

### 2.7 日期 / 数字格式随 locale 变化

- `util/Fmt.java` 移除固定 `Locale.getDefault()` 的静态 formatter，按 `LanguageManager.effectiveLocale()` 每次格式化：
  - 日期：中文 `yyyy年M月d日 HH:mm` / `yyyy年M月d日`；英文 `d MMM yyyy HH:mm`；土语 `d MMM yyyy HH:mm`（月份缩写 `Dec` / `Ara`）。
  - 金额：`String.format(effectiveLocale, "%,.2f", ...)`：英文/中文 `USD 1.60`，土语 `USD 1,60`。
- `ApiClient` 的 `Accept-Language` 跟随 `effectiveLocale().toLanguageTag()`（后端当前未使用该头，见剩余风险）。

### 2.8 文案与硬编码清理

- 第一版已修复 `DemandCreateActivity` 复核页 `"No Brand"`、`"pcs"` 硬编码为 `R.string.no_brand` / `R.string.unit_pcs`（`brandOrDefault()`/`defaultUnit()` 中发给后端的协议默认值保持原字面量，非 UI 文案）。
- `QuoteActivity` 费用匹配用中文关键词改为 Unicode 转义 `"\u8fdb\u53e3\u7a0e"`（数据匹配，不是 UI 文案）。
- 第二版新增 4 个 key（三语各一份）：`language_short_zh`、`language_short_en`、`language_short_tr`、`language_button_desc`；语言本名/短代码三语一致，已加入审计白名单。
- `LanguageButton`、`LanguageDialog`、`ProfileFragment` 全部走 `R.string`；Java 源码无原始中文字符。
- 布局仅剩 `activity_demand_create.xml` 步骤序号 `01`–`04` 为数字字面量（几何标记，非文案，审计显式允许）。

## 3. 三语 key 核对结果

审计脚本：`scripts/check-android-i18n.py`（仅用 Python 标准库）。

```powershell
python scripts\check-android-i18n.py
```

本次运行输出：

```text
locale en (values): 464 keys
locale zh (values-zh): 464 keys
locale tr (values-tr): 464 keys
PASS zh key set matches en (464 keys)
PASS tr key set matches en (464 keys)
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

1. **key 集合一致**：`values` / `values-zh` / `values-tr` 各 464 个 key（第一版 455 + 5 个语言全名/跟随系统 key + 4 个短代码/无障碍描述 key），双向差集为空。
2. **占位符一致**：`%1$s` / `%2$d` 等格式占位符三语完全一致。
3. **无未翻译残留**：除白名单（`RiPick`、`SKU`、`MOQ`、`Model`、纯格式串、`+90`、邮箱/国家示例、语言本名 `中文/English/Türkçe`、短代码 `中/EN/TR`、`language_note`）外，中文/土语没有值与英文完全相同。
4. **无硬编码 UI**：布局无字面 `text/hint/contentDescription`（步骤数字除外）；Java 无原始汉字，无 `setText/setTitle/setMessage/Toast/按钮` 等字面文案（`"-"`、`"@"` 等符号占位除外）。
5. **引用可解析**：布局/菜单/Java 引用的 367 个 `@string` / `R.string` key 在三套资源中全部存在。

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

### 4.2 右上角按钮切换验证（本轮重点）

通过 `adb shell input tap/text` + `uiautomator dump` 真实点击界面控件（非直接改偏好）验证：

| 入口 / 页面 | 操作 | 结果 |
| --- | --- | --- |
| 登录页右上角按钮 | 中文 → English → Türkçe 各切一次 | 每次均停留在 `LoginActivity`，登录按钮/输入框文案立即变新语言，按钮代码变为 `中`/`EN`/`TR`；三语截图 `login-*.png` |
| 登录页右上角按钮 → 杀进程 | 选 Türkçe 后登录并 `am force-stop` 再启动 | 冷启动保持土耳其语（`Günaydın`、按钮 `TR`），仍在 `MainActivity` 且登录态保留 |
| 首页右上角按钮 | 打开弹窗截图；Türkçe → 中文 → English 切换 | 首页立即刷新（`早上好` / `Good morning`），仍停留首页；通知铃铛位置不变、无重叠 |
| 商品列表右上角按钮 | English → Türkçe → 中文 | 列表页原地重建并停留商品页；标题/提示/价格为对应语言（`USD 1,60` / `USD 1.60`） |
| 需求详情左上返回 + 右上按钮 | 中文 → Türkçe | 仍停留 `DemandDetailActivity`，Toolbar 标题与按钮刷新为 `Talep detayı` / `TR`，无重叠 |
| 新增需求右上角按钮 | Türkçe → 中文 → English | 仍停留 `DemandCreateActivity`，标题/按钮刷新，返回按钮不被遮挡 |
| 我的页语言行 | 三语弹窗 | 保留且与右上角按钮使用同一 `LanguageDialog`，选项/选中态一致 |
| 首页右上角按钮 → 跟随系统 | Türkçe → 跟随系统 | 立即变为 `Follow system (English)` 并显示英文（模拟器系统 `en-US`）；Profile 行同步显示 `Follow system (English)` |

本轮自动断言共 135 项全部 PASS（含 1.3x 收尾），第一轮 44 项语言/持久化断言仍有效（核心 `LanguageManager` 未改逻辑，仅新增短代码与共享弹窗）。

**14 个顶栏按钮位置/尺寸实测（uiautomator bounds）**：

| 页面 | 语言按钮 bounds（px） | 关键对照（无重叠/未遮挡） |
| --- | --- | --- |
| 首页（tr / zh / en） | `[736,160][880,286]` / `[744,160][880,286]` / `[736,160][880,286]` | 通知铃铛 `[901,160][1027,286]` 不变；按钮 144/136×126px |
| 登录（en / zh） | `[894,160][1038,286]` / `[902,160][1038,286]` | 品牌 `RiPick` `[435,454][645,556]` 不重叠 |
| 注册（@1.3x tr） | `[850,202][1006,328]` | 返回 `[53,202][179,328]`；标题 `[190,192][839,280]` 不重叠 |
| 新增需求（tr） | `[883,180][1027,306]` | 返回 `[21,190][147,316]`；标题 `[158,155][870,243]` 不重叠 |
| 商品列表（en / tr @1.3x） | `[883,196][1027,322]` / `[871,212][1027,338]` | 搜索框 `[163,423][890,560]` 不重叠 |
| 报价列表（zh） | `[891,192][1027,318]` | 标题/副标题结束 x=870，不重叠 |
| 拼单列表（zh） | `[891,192][1027,318]` | Spinner 独立一行 `[53,361][389,487]` |
| 通知（zh） | `[891,205][1027,331]` | 「全部标为已读」`[741,356][1027,482]` 独立下一行右对齐，完整可见 |
| 需求详情（zh / tr / tr @1.3x） | `[912,138][1048,264]` / `[904,138][1048,264]` / `[892,138][1048,264]` | 工具栏标题 tr@1.3x `[157,157][507,245]`，不重叠 |
| 商品详情 / 报价 / 拼单详情 / 跟进 / 附件 | 均为 `[904,138][1048,264]`（en） | 与 Toolbar 标题/返回图标不重叠；FollowUp 从通知进入、Attachment 从报价附件 `code.png` 进入实测 |

### 4.3 1.3x 系统字体验证

设置 `adb shell settings put system font_scale 1.3`：

- `home-tr-font-1.3x.png`：土耳其语首页顶栏语言按钮 `[724,160][880,286]`（156×126px，仍 ≥48dp），通知铃铛 `[901,160][1027,286]` 未移动/未遮挡；日期 `21 Ara 2026`、欢迎语完整显示。
- `products-tr-font-1.3x.png`：商品页标题/副标题在 `weight=1` 列内换行，语言按钮 `[871,212][1027,338]` 与搜索框 `[163,423][890,560]` 不重叠。
- `demand-detail-tr-font-1.3x.png`：Toolbar 标题 `Talep detayı` `[157,157][507,245]` 与按钮 `[892,138][1048,264]` 不重叠，返回图标正常。
- `profile-tr-font-1.3x.png`：`Profil`、`Müşteri`、`İletişim`、`Profili düzenle`、`Çıkış yap`、`Dil / Türkçe` 均完整显示；底部导航 `Talepler | Ürünler | Ortak alım | Teklifler | Profil` 五个标签都在各自 item 内。
- `language-dialog-tr-font-1.3x.png`：标题 `Dil`、四个选项（最长 `Sistemi takip et`）行宽 70–1010、行高 126px；`İptal` 边界 `[716,1480][947,1606]` 在屏幕内。
- 登录页 1.3x 土语实测：按钮 `[882,160][1038,286]`，与品牌 `RiPick` `[435,454][645,556]` 不重叠；注册页 1.3x 土语 `Hesap oluştur` 标题/副标题与按钮/关闭按钮均不重叠。
- 验证后已恢复 `font_scale=1.0` 并把语言切回默认「跟随系统」。

## 5. 截图索引

目录：`deliverables/screenshots/android-i18n/`（全部 1080×2400，AVD `cb_api34`，共 28 张）。

| 文件 | 页面 / 内容 | 语言 / 字体 |
| --- | --- | --- |
| `profile-zh.png` | 我的（含「语言 / 中文」行） | 中文，1.0x |
| `profile-en.png` | Profile（含 Language / English 行） | English，1.0x |
| `profile-tr.png` | Profil（含 Dil / Türkçe 行） | Türkçe，1.0x |
| `profile-system-en.png` | 我的：默认跟随系统 `Follow system (English)` | 跟随系统（en-US），1.0x |
| `language-dialog-zh.png` | Profile 语言选择弹窗 | 中文，1.0x |
| `language-dialog-en.png` | Language 选择弹窗 | English，1.0x |
| `language-dialog-tr.png` | Dil 选择弹窗 | Türkçe，1.0x |
| `home-language-dialog-tr.png` | 从**首页右上角按钮**打开的语言选择弹窗 | Türkçe，1.0x |
| `login-zh.png` | 登录页（右上角语言按钮 `中`） | 中文，1.0x |
| `login-en.png` | 登录页（右上角语言按钮 `EN`） | English，1.0x |
| `login-tr.png` | 登录页（右上角语言按钮 `TR`） | Türkçe，1.0x |
| `home-zh.png` | 首页（右上角语言按钮 `中` + 通知铃铛） | 中文，1.0x |
| `home-en.png` | 首页（右上角 `EN` + 通知铃铛） | English，1.0x |
| `home-tr.png` | 首页（右上角 `TR` + 通知铃铛） | Türkçe，1.0x |
| `products-zh.png` | 商品列表（标题/副标题 + 右上角按钮） | 中文，1.0x |
| `products-en.png` | 商品列表（右上角 `EN`） | English，1.0x |
| `products-tr.png` | 商品列表（右上角 `TR`，价格 `USD 1,60`） | Türkçe，1.0x |
| `demand-detail-zh.png` | 需求详情（Toolbar 按钮） | 中文，1.0x |
| `demand-detail-tr.png` | 需求详情（Toolbar 按钮，原地切换后） | Türkçe，1.0x |
| `new-demand-zh.png` | 新增需求（返回 + 标题 + 右上角按钮） | 中文，1.0x |
| `new-demand-en.png` | 新增需求 | English，1.0x |
| `new-demand-tr.png` | 新增需求 | Türkçe，1.0x |
| `home-tr-font-1.3x.png` | 首页顶栏（语言按钮 + 通知铃铛）1.3x | Türkçe，1.3x |
| `products-tr-font-1.3x.png` | 商品列表顶栏 1.3x | Türkçe，1.3x |
| `demand-detail-tr-font-1.3x.png` | 需求详情 Toolbar 1.3x | Türkçe，1.3x |
| `profile-tr-font-1.3x.png` | 我的页 + 底部导航 1.3x | Türkçe，1.3x |
| `language-dialog-tr-font-1.3x.png` | 语言选择弹窗（Profile 行打开）1.3x | Türkçe，1.3x |

> 说明：截图中的商品名/需求名/客户名等业务数据来自后端演示库（如「电池」「Anadolu 采购负责人」），不是 App 界面文案；界面标签、按钮、状态、日期/价格格式均由 App 三语 strings 与 locale 格式化生成。

## 6. 剩余风险

1. **后端返回的数据与未知错误消息**：产品/需求标题、描述、消息内容、客户名等业务数据由后端单语演示库提供，截图里仍可见中文数据；`ErrorText` 只对已知错误码映射三语，未识别错误码的 `message` 会原样透传。客户端已按当前语言发送 `Accept-Language`，当前后端未按该头本地化；全链路三语需要后端补多语言字段/消息。
2. **系统与第三方控件**：输入法、系统权限/分享等系统 UI 跟随系统语言，不随 App 内选择变化；AndroidX Material 自带文案由库资源与 App locale 共同决定，本次未逐一遍历所有系统控件的无障碍文本。
3. **系统「应用语言」设置与本 App 偏好的优先级**：因声明了 `localeConfig`，Android 13+ 系统设置页也能修改本 App 语言；本 App 以 `app_language.xml` 为准，冷启动会按 App 内选择应用，若用户在系统设置里另行修改，可能被 App 内旧偏好覆盖，后续需决定是否双向同步。
4. **顶栏按钮与更长语言**：已按当前三语（含土耳其语）在 1.0x/1.3x 验证无重叠；若未来新增德语等更长语言或系统字体 ≥2.0x，Toolbar 标题会被截断、顶栏按钮可能挤占标题空间，需要再复审或为标题配置 `autoSizeText`。
5. **日期/数字为简化处理**：日期统一 24 小时制 `HH:mm`、未跟随系统 12/24 小时偏好；数量未加千分位；货币仍为「币种代码 + 空格 + 数字」，未做币种符号/位置本地化。
6. **验证覆盖**：14 个顶栏按钮均做了运行时存在/尺寸/无重叠检查，其中登录、首页、商品、需求详情、新增需求实测了点击切换；注册页、通知、拼单、报价、商品详情、拼单详情、跟进、附件页主要通过共享组件与布局约束验证（FollowUp 从通知进入、Attachment 从报价附件进入实测按钮位置）。未构建签名 release、未在实体机验证各厂商 ROM 字体/语言行为。
7. **通知页布局调整**：为避免土语长词在顶栏挤压，通知页「全部标为已读」由原来与标题同一行改为标题行下方右对齐；功能与按钮未变，仅位置调整。

## 7. 变更文件清单

- 新增：
  - `android/app/src/main/java/com/crossborder/procurement/android/util/LanguageManager.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/LanguageDialog.java`
  - `android/app/src/main/java/com/crossborder/procurement/android/ui/LanguageButton.java`
  - `android/app/src/main/res/xml/locales_config.xml`
  - `android/app/src/main/res/drawable/ic_language.xml`
  - `scripts/check-android-i18n.py`
  - `deliverables/screenshots/android-i18n/*.png`（28 张）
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
# 文案/硬编码审计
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
