# RiPick Android 视觉改版报告

## 1. 结论

- 分支：`qa4862741/android-ui-redesign`，基于本地 `main`（`88ffe2a`）。
- 范围：只改 `android/` 的 UI 层（主题 token、页面结构、组件、三语文案、少量格式化/适配器）。网络层、Repository、报价/出货标准业务逻辑、后端、运营后台、Flyway 均未改。
- 视觉方向：**Harbour Manifest / 港口舱单**。报价单/装箱单的表线与列对齐、货柜编号式等宽数字、报关章式状态；全局只有报价详情抬头一处大胆。
- 构建与实机：`assembleDebug` 通过；Pixel 6 / API 34 模拟器实际登录、切土耳其语、放大字体 1.3x 截图验证。

## 2. 设计 token 摘要

| token | 值 | 用途 |
|---|---|---|
| `brand` harbor | `#0F5B66` | 主操作、选中态、章戳边框 |
| `brand_dark` | `#0A343A` | 正文/抬头墨色 |
| `brand_soft` | `#E1EDEE` | 主色容器、章节底 |
| `background` manifest | `#F1F3ED` | 页面纸底（冷灰绿，非奶油） |
| `surface` sheet | `#FCFCFA` | 单据/表格承载面 |
| `ink` | `#14292C` | 正文 |
| `ink_secondary` / steel | `#526064` | 次要文字、表头 |
| `line` / `line_strong` | `#D8DED3` / `#B7C1B4` | 1dp 表线 |
| `red` seal | `#A83A2C` | 拒绝、取消、过期 |
| `green` | `#1D6B48` | 接受、完成 |
| `amber` | `#7A4E00` | 待处理、提示 |

- 对比度实测（WCAG）：正文/纸底 13.58:1，次要/单据 6.36:1，港口青/单据 7.55:1，白/港口青 7.75:1，封条红/红底 5.13:1，琥珀/琥珀底 5.89:1，绿/绿底 5.46:1。全部 ≥ 4.5:1。
- 间距：4/8/12/16/20/24/32/40dp 阶梯；圆角：sheet/field/stamp 统一 2dp；描边：1dp 表线，章戳 1.5–2dp。
- 字体：`sans-serif` 为全局声音；`sans-serif-condensed` 只用于报价抬头大金额；`monospace` 用于编号/金额/数量/日期。金额与数量 TextView 加 `fontFeatureSettings="tnum"`。
- 字号阶梯：抬头金额 34sp、页面标题 24sp、区块 17sp、正文 14.5sp、说明 12sp、数据 13sp、数据大 20sp、章戳 11.5sp。
- 章戳：矩形 + 描边 + 文字；待处理为虚线、进行中为 1.5dp 实线、接受为 2dp 重线、拒绝为 1.5dp 红线——颜色之外还有形状与文字。
- 触控：按钮 minHeight 52dp；图标按钮 48dp；筛选片 Material 最小触控扩展 48dp。

## 3. 改动文件清单

### Java（17）
- `android/app/src/main/java/.../adapter/QuoteAdapter.java`（新增）
- `.../adapter/DemandAdapter.java`、`ProductAdapter.java`、`GroupAdapter.java`
- `.../ui/QuoteActivity.java`、`ProductDetailActivity.java`、`QuotesFragment.java`
- `.../ui/DemandListFragment.java`、`ProductListFragment.java`
- `.../ui/DemandDetailActivity.java`、`GroupDetailActivity.java`、`DemandCreateActivity.java`、`FollowUpActivity.java`
- `.../ui/RegisterActivity.java`（提示/默认国家归入 strings）
- `.../util/Badge.java`、`Fmt.java`
- `.../data/ApiCallback.java`

### 资源
- `values/colors.xml`、`dimens.xml`、`themes.xml`、`strings.xml`
- `values-tr/strings.xml`
- `values-zh/strings.xml`（新增，完整 378 条）
- 布局：`activity_login`、`activity_main`、`activity_product_detail`、`activity_quote`、`activity_register`、`fragment_demand_list`、`fragment_group_list`、`fragment_product_list`、`fragment_profile`、`fragment_quotes`、`item_demand`、`item_fee`、`item_group`、`item_notification`、`item_product`、`item_quote`（新增）
- drawable：`bg_stamp_{neutral,pending,active,good,bad}`（新增）、`bg_note_warn`、`bg_promo_dashed`、`bg_rule_dashed`、`ic_paperclip`（新增）、`bg_status`、`bg_soft`、`bg_placeholder`、`bg_icon_button`、`bg_icon_square`、`bg_image_fallback`、`bg_avatar`、`bg_upload_dashed`、`bg_input`、`bg_input_focused`

### 文档 / 截图
- `docs/07-Android-视觉改版设计说明.md`（新增）
- `docs/08-Android-视觉改版报告.md`（本文件）
- `docs/06-界面改版说明.md`（加“已被 07 取代”的历史说明）
- `deliverables/screenshots/android-ui-redesign/`（27 张，见第 6 节）

## 4. 每屏布局选择

| 屏幕 | 结构 |
|---|---|
| 登录 | 品牌竖条 + wordmark、副标题、一张表单纸、底部安全说明；无插画、无英雄区 |
| 首页 | 日期 folio + 三列台账（Active/Quoted/Group，客户端从已加载需求派生）+ 查找框 + 虚线询价条 + 需求表行 |
| 商品列表 | 单列目录台账：72dp 缩略图 + 名称/分类/副标题/SKU + 右对齐等宽价格/MOQ；分类为 2dp 直角筛选片 |
| 商品详情 | 220dp 图版 + 参考价块 + 品牌/SKU/商品编号/发布日对齐表 + 规格/描述 + 固定底部报价栏 |
| 报价列表 | 报价登记簿：报价/需求号（等宽）+ 章戳 + 产品 + 数量/更新日；不再复用需求卡 |
| 报价详情 | **单据抬头**：章戳 + 报价号/版本 + 34sp condensed 金额 + 单价/数量；撕口式出货标准（含附件入口）；费用表、条款表、琥珀提示条、接受/调整/拒绝 |
| 我的 | 账户卷宗：姓名 + 用户名（等宽）+ 表线字段 + 语言/服务器/版本；退出为红色描边 |

## 5. 验证命令与结果

```text
# 构建（工作区本地 Gradle home，离线）
cd android
GRADLE_USER_HOME=<worktree>/.gradle-home ./gradlew --offline assembleDebug --no-daemon
=> BUILD SUCCESSFUL

# Android 单元测试任务
./gradlew --offline testDebugUnitTest --no-daemon
=> BUILD SUCCESSFUL; :app:testDebugUnitTest NO-SOURCE
   （android/app/src 下没有 test/androidTest 源码，故无测试可跑）

# 后端未改确认
git status --short backend            => 空
git diff -- .gitignore               => 空
```

实机验证（Pixel 6 / API 34 / x86_64，headless 模拟器）：

- `adb install -r app-debug.apk`，以 `customer1 / customer123` 登录 demo H2 后端。
- 通过本地 demo 接口把 `QT-DEMO-0001` 接受并上传一份出货标准 + PNG 附件（仅写 H2 demo 数据，未改后端代码；`backend/data`、`backend/storage` 均在 `.gitignore` 内）。
- 英文截图 7 屏 + 滚动 3 屏；`cmd locale set-app-locales ... --locales tr-TR` 后土耳其语 7 屏；`settings put system font_scale 1.3` 后 3 屏。所有截图 1080×2400。
- 土耳其语不溢出：`Ortak alım` 标签 141px < 216px 单 tab 宽；`Kabul edildi`、`Sevkiyat standardı`、`Müşteri kodu`、`Tahmini süre` 等均在控件边界内。
- 1.3x：首页三列台账、底部导航、报价抬头、商品详情固定栏均无裁切/重叠；`Request a quotation` 与价格、MOQ 分列不重叠。

## 6. 截图清单

目录：`deliverables/screenshots/android-ui-redesign/`

### before（7，来自 main 既有实机截图，同一基线 `88ffe2a`）
- `before-01-login.png`
- `before-02-home-demands.png`
- `before-03-products.png`
- `before-04-product-detail.png`
- `before-05-quote-list.png`
- `before-06-quote-detail-shipping.png`
- `before-07-profile.png`

### after（英文，10）
- `after-01-login.png`
- `after-02-home-demands.png`
- `after-03-products.png`
- `after-04-product-detail.png`
- `after-05-quote-list.png`
- `after-06-quote-detail.png`（含出货标准卡片与附件入口）
- `after-07-profile.png`
- `after-08-home-scrolled.png`
- `after-09-product-detail-scrolled.png`
- `after-10-quote-detail-scrolled.png`

### after 土耳其语（7）
- `after-tr-01-login.png`
- `after-tr-02-home.png`
- `after-tr-03-products.png`
- `after-tr-04-product-detail.png`
- `after-tr-05-quote-list.png`
- `after-tr-06-quote-detail.png`
- `after-tr-07-profile.png`

### after 1.3x 系统字体（3）
- `after-11-font-scale-1.3-home.png`
- `after-12-font-scale-1.3-quote.png`
- `after-13-font-scale-1.3-product.png`

## 7. 自评与“摘掉一件配饰”

- **摘掉**「我的」页 `Account` 副标题（与 `Profile` 重复、无信息）。
- **摘掉**金额为零的优惠行（不再打印 `−USD 0.00`）。
- 保留报价抬头的 34sp condensed 金额作为唯一大胆处；保留虚线撕口，因为它编码抬头/出货标准的单据边界；保留首页三列台账，因为它是路上最先要看的三个数。
- 局限：本模型不支持图片输入，截图自评通过 `uiautomator` 层级 bounds + 像素抽样完成，未做人工目测；建议评审时再看一遍 27 张图。

## 8. 未做的取舍

- **深色模式**：现有工程无 `values-night`，本次不引入半套。深色下章戳红/绿/琥珀与纸面差需要重新验证对比度，建议后续单独补 `values-night/design_tokens` 并用同一脚本验收。
- **不改网络/Repository/业务逻辑**：只改主题、页面结构、组件、适配器与文案/格式化；报价接受、出货标准可见性等规则原样保留。
- **首页台账是客户端派生**：从已加载的 50 条需求计数，不加后端聚合字段；换页/筛选后数字随当前页变化。
- **商品列表从双列图墙改为单列目录**：牺牲图片面积，换取价格/MOQ 的横向对齐与路上可读性。
- **不新增依赖**：只用系统字体与仓库内已有资源。
- **不开 PR、不合并 main**：按任务要求只推分支，等待主人批准。

## 9. 剩余风险

1. 后端生成的报价/通知/商品正文仍为中文（demo 数据）；客户端只负责界面文案三语，未翻译业务正文。要彻底三语需后端字段或翻译策略（不改契约的前提下只能记录）。
2. 报价列表没有金额列：`DemandSummary` 不含报价总额，要显示需后端新增字段；本次未改后端。
3. 深色模式缺位（见第 8 节）。
4. 出货标准附件预览沿用既有 `AttachmentActivity`/WebView，未在本次重做；复杂 PDF 的渲染取决于系统 WebView。
5. 系统字体：OEM 的 `monospace` / `sans-serif-condensed` 字形可能与模拟器不同；未内置字体，避免新增资源与许可问题。
6. 1.3x 下 Material `BottomNavigationView` 标签未随缩放明显变大（平台控件行为）；土耳其语在 1.0x 已验证，1.3x × 土耳其语组合未单独截图。
7. `No Brand` / `pcs` 仍作为后端协议默认值保留，界面摘要显示本地化标签；若后端要求纯本地化数据需另议。
8. 已接受报价仍显示禁用状态的 `Accept plan`（既有行为）；可在后续改为隐藏。

## 10. 提交与 compare

- Compare：https://github.com/qa4862741/crossborder-procurement/compare/main...qa4862741/android-ui-redesign
- 基线：`88ffe2a`（本地 main）。
- 主提交（代码 + 资源 + 27 张截图 + 设计说明 + 本报告初稿）：
  `7a17fb1602ea55670673e9e58906af95badb6149`（短 `7a17fb1`）。
- 后续补丁（登记页提示资源化、输入框 token 对齐、报告 hash 回填）见分支最新 HEAD；
  远端 ref 以 `git ls-remote --heads origin qa4862741/android-ui-redesign` 为准。
- 未开 PR、未合并 main，等待主人批准后再由协调者安排。
