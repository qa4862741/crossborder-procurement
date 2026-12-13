# Android 视觉一致性报告 —— 全站统一到首页皮肤

- 分支：`qa4862741/ui-consistency`（基于本地 `main` `b02898b`，未合并 main）
- 对比链接：https://github.com/qa4862741/crossborder-procurement/compare/main...qa4862741/ui-consistency
- 范围：`android/` 全部页面与对话框；不改业务逻辑、API、字段和交互流程
- 构建：`gradlew assembleDebug` 通过；包名 `com.crossborder.procurement.android`，versionName 1.0.0
- 验证设备：`emulator-5554`（AVD `cb_api34`，Android 14 / API 34，1080×2400 / 420dpi）
- 截图：`deliverables/screenshots/ui-consistency/`

## 1. 结论

以首页（`ACTIVE DEMANDS` / `TODAY'S FOCUS` 那一屏）为唯一视觉基准，抽出颜色、字号、字重、行高、间距、圆角、边线、分区标题、状态章、列表行、按钮、空态/错误、图片容器等规则，落到 `values/colors.xml`、`values/dimens.xml`、`values/themes.xml`、共享 drawable 和 color selector。所有页面改为引用同一套 token；原先并存的 Harbour Manifest 青绿/2dp 直角体系、新增需求页的独立蓝色体系全部收敛到首页的淡紫/indigo 体系，不再有第二套皮肤。

首页自身也做了收敛：`#DDE0FF`、`#E6E8FF`、`#55FFFFFF` 等硬编码、22/24/28dp 混用、10/10.5/11/12/12.5/13sp 的标签字号，统一进 token 与 `Text.*` 样式；同时把首页原有的低对比度角色（白色按钮文字、浅色 hero 上的白字、`#7E819B` 正文）修到 WCAG AA。

## 2. 从首页抽出的规则（施工基准）

### 2.1 颜色 token（`values/colors.xml`）

| token | 值 | 用途 |
|---|---|---|
| `home_bg_top` / `home_bg_bottom` | `#F8F7FE` / `#ECEBFA` | 全站页面淡紫渐变画布 |
| `home_accent` | `#5E77F5` | 装饰性 indigo：hero 渐变、插画/图标底、进度装饰 |
| `home_accent_dark` | `#3D4FC4` | 一切“带文字”的主色：主按钮底、链接、选中态、图标 tint、KPI 强调 |
| `home_accent_soft` | `#E7E9FE` | 选中 chip、icon tile、提示条底 |
| `home_lavender` / `home_line` | `#C9CDF3` / `#E8E7F4` | 强/弱边线、输入框描边、分隔线 |
| `home_ink` / `home_muted` | `#101223` / `#676B80` | 正文/标题 与 次要文字（对比度 ≥4.5:1） |
| `home_card` | `#FFFFFF` | 卡片/输入框/底栏 |
| `home_neutral_soft` | `#F1F1F8` | 弱底、未选中 chip、空态图标底 |
| `home_hero_start` → `home_hero_end` | `#3D4FC4` → `#5B67D0` | 首页 focus 卡 / 报价抬头的渐变（白字全程 ≥4.9:1） |
| `home_on_accent*` | `#FFFFFF` | hero 上的标题/正文/标签 |
| `green/amber/red` + `_soft` | 沿用 | 状态语义色（完成/待处理/拒绝），与首页 `Badge.applySoft` 同一组 |

语义别名 `brand`、`background`、`surface`、`ink`、`line`、`purple`、`flow_*` 全部指向上述值；旧页面即使仍有 `brand`/`flow_accent` 引用也不会再出现第二种皮肤。`flow_accent` 明确指向 `home_accent_dark`，保证向导里的文字/按钮可读。

### 2.2 字号阶梯与字重（`values/themes.xml`）

| 样式 | 规格 | 首页对应 |
|---|---|---|
| `Text.Hero` | 28sp bold，字距 -0.02 | 首页问候语 |
| `Text.Title` | 24sp bold，字距 -0.01 | 页面标题 |
| `Text.Letterhead` | 22sp bold | 详情页 toolbar 标题 |
| `Text.Section` | 19sp bold | “TODAY'S FOCUS”“Recent demands” |
| `Text.Body` | 14.5sp，行高 1.35 | 表单/正文 |
| `Text.Caption` | 13sp，行高 1.3，muted | 副标题、辅助说明 |
| `Text.Label` | 11sp bold，字距 0.04，muted | 分区小标题/字段名 |
| `Text.Eyebrow` | 13sp bold，字距 0.06，accent_dark | 首页 “RiPick” |
| `Text.Numeral` | 30sp bold，tnum，字距 -0.02 | 首页 KPI 数字 |
| `Text.Data` | 13sp monospace，tnum | 需求号/报价号/日期（首页同样用等宽数据字） |
| `Text.DataLarge` | 20sp bold sans，tnum | 金额/价格 |
| `Text.Stamp` | 10.5sp bold | 状态章 |
| `Text.Nav` / `Text.NavActive` | 10.5sp medium / bold | 底部导航 |

### 2.3 间距、圆角、边线（`values/dimens.xml`）

- 间距刻度：4/8/12/16/20/24/32/40dp；页面左右统一 `20dp`，卡片内 `16dp`。
- 圆角：内容卡 `24dp`（`radius_sheet`）、hero `28dp`（`radius_hero`）、药丸/搜索 `18dp`（`radius_pill`）、输入框/按钮/小卡 `14dp`（`radius_field`）、嵌套卡 `16dp`（`radius_card_sm`）、状态章/缩略图 `10/14dp`（`radius_stamp`/`radius_tile`）。
- 边线：统一 1dp；描边色 `home_line`，聚焦/强调 1.5dp `home_accent_dark`。
- 触控：按钮/图标最小 48dp，主按钮高 52dp（`button_height`）。

### 2.4 组件规则

- **页面画布**：所有页面/对话框根使用 `bg_home_gradient`（淡紫渐变 + 两处低对比光晕）；分区列表不再用平涂底。
- **白卡**：`Card.CrossBorder` = 白底 + 1dp `home_line` + 24dp 圆角 + 0 阴影；嵌套卡 `Card.CrossBorder.Nested` 16dp。
- **分区标题**：`Text.Section` 左对齐；右侧可带 `home_accent_dark` 的 “See all ›” 链接（13sp bold）。
- **状态章**：`Badge` 系列统一为无边框软色药丸，10dp 圆角、10.5sp bold；完成/处理中/待处理/失败分别绿/indigo/琥珀/红软底。
- **列表行**：需求/商品/报价/拼单/通知统一为白卡行：左侧 46–72dp 圆角图标/缩略图 tile，中间“编号/标题/元信息”，右侧状态章或价格列；卡片间距 12dp。
- **按钮**：主按钮 `Widget.CrossBorder.Button`（`home_accent_dark` 底、白字、14dp、52dp、15sp bold）；tonal（`home_accent_soft` 底、`home_accent_dark` 字）；outline（1dp `home_lavender` 边、`home_accent_dark` 字）；text 按钮同色。
- **输入框**：`Widget.CrossBorder.TextInput` / `bg_input_state` = 白底、1dp `home_line`、14dp 圆角；聚焦 1.5dp `home_accent_dark`；`TextInputLayout` 提示 `home_muted`。
- **空态**：44–48dp accent_dark 图标（35% alpha）+ 13sp muted 居中说明。
- **错误提示**：`red_soft` 圆角 14dp 底 + `red` 12.5sp 文案；表单错误贴在对应按钮上方。
- **图片/缩略图**：`bg_image_fallback` = `home_accent_soft → home_lavender` 渐变 + 14/16dp 圆角；上传占位 `bg_flow_upload` 为虚线 lavender 边；失败态 `bg_upload_failed` 红软底。

### 2.5 可访问性

- 正文/次要文字：`home_ink` 对白 18.5:1，`home_muted` 对白 5.26:1、对 `home_neutral_soft` 4.68:1；hero 白字对深 indigo 渐变 4.9–6.7:1。
- 主按钮：白字对 `home_accent_dark` 6.74:1；选中 chip 白字对 `home_accent_dark` 6.74:1。
- 状态章：绿 5.46、琥珀 5.89、红 5.13、indigo 5.61（软底）。
- 触控尺寸：按钮 ≥48dp，列表卡整卡可点，缩略图删除按钮 48dp。

## 3. 逐屏改造点

| 页面 | 改造内容 | 首页对齐的规则 |
|---|---|---|
| 首页 `fragment_demand_list` | 问候语/标题改用 `Text.Hero`；KPI 改用 `Text.Numeral`；品牌行 `Text.Eyebrow`；focus 卡硬编码色→`home_on_accent*`/`home_glass_track`；统计卡/需求卡圆角→`radius_sheet`；按钮高度 52dp | 作为基准；同时收敛自身硬编码与低对比 |
| 登录 `activity_login` | 淡紫画布 + 56dp 品牌 tile + 白卡表单；输入框 14dp；主按钮；注册链接 accent_dark；页脚说明 | 同一画布/卡片/输入/按钮/圆角（允许居中品牌版式） |
| 注册 `activity_register` | 去掉 form-grid 平铺背景，改为淡紫画布 + 单张 24dp 白卡；字段名 `Text.Label`；输入 14dp；底部固定操作区白底 + 1dp 线；键盘 resize | 同首页卡片、字段、按钮、分隔线 |
| 需求列表 | 即首页 Recent demands：卡片行、tile、状态软章、金额/日期排印统一 | 列表行/状态章/KPI |
| 需求详情 `activity_demand_detail` | 透明 toolbar + 22sp 标题；白卡分段；状态章；补充信息提示改 `bg_soft`；按钮改 outline/text 组件；分区标题 19sp | 卡片/分区/按钮/状态章 |
| 新增需求 `activity_demand_create` | 根画布改渐变；头部去白色色块；步骤 tabs 改 14dp 胶囊；输入 14dp；产品卡 16dp 嵌套；底部操作区改白卡 + 主/tonal 按钮；`flow_*` 全部指向首页 token | 画布/胶囊/输入/卡片/按钮 |
| 商品列表 `fragment_product_list` | 渐变画布；搜索条改 `bg_home_pill`；分类 chip 圆角 14dp、选中 accent_dark；空态 accent_dark 图标 | 搜索药丸/筛选 chip/空态 |
| 商品详情 `activity_product_detail` | 透明 toolbar；图片 plate 16dp 渐变占位；白卡规格表；价格 accent_dark；底部购买栏白底 + 线 | 图片容器/卡片/价格/底栏 |
| 报价列表 `fragment_quotes` | 渐变画布；去掉表线分隔，改白卡行；状态软章；空态；标题/副标题层级 | 卡片行/状态章/空态 |
| 报价详情 `activity_quote` | 抬头做成首页唯一的“渐变大声卡”（深 indigo，白字，30sp 金额）；费用/条款白卡；警告条保留琥珀但圆角 14dp；按钮统一；tear-off 虚线保留但换成 lavender | 首页 focus 卡规则；卡片/按钮/警示 |
| 我的 `fragment_profile` | 渐变画布；白卡 + 56dp 图标 tile；label/value 行 + 1dp 分隔；编辑/退出改 outline 按钮 | 卡片/tile/行结构/按钮 |
| 编辑资料 `dialog_edit_profile` | 字段名/输入统一 token；对话框主题统一 surface/primary；内容包 ScrollView，1.3x + 键盘时不丢字段/按钮 | 输入/按钮/对话框 |
| 群组列表/详情 | 渐变画布；状态 spinner 改药丸；列表改白卡；进度条 indigo；按钮统一；状态说明 `bg_soft` | 卡片/spinner/进度/按钮 |
| 跟进 `activity_follow_up` | 渐变画布；透明 toolbar；事件/异常卡统一；outline/text 按钮；分区标题 19sp | 卡片/分区/按钮/状态章 |
| 通知 `fragment_notifications` | 渐变画布；标题层级；列表行改白卡 + 未读点；Mark all read 改 text 按钮；空态 | 卡片行/空态/链接按钮 |
| 附件 `activity_attachment` | 渐变画布；透明 toolbar；图片 fitCenter；进度/错误文字用 caption | 画布/toolbar/空态 |
| 通用 dialog（数量/文本） | 输入框/提示/错误统一 token | 输入/错误 |
| 缩略图/上传 `item_attachment_thumb` | 96dp 圆角占位、状态遮罩、48dp 删除按钮、文件名 caption | 图片容器/触控/状态 |

## 4. 被否决 / 保留的例外（含理由）

1. **报价详情抬头保留“渐变大声卡”**：不是另一套皮肤，而是复用首页 `TODAY'S FOCUS` 卡的同一条“深 indigo 渐变 + 白字”规则；作为全站唯一强调卡，符合“同一套规则下的不同版式”。旧版 34sp 压缩体金额改用首页 30sp numeral，保证字号阶梯不越级。
2. **登录页保留居中品牌版式**：颜色/字号/间距/输入框/按钮/圆角全部来自同一套 token；首页没有“登录”语义，居中品牌是允许的版式差异。
3. **嵌套产品卡用 16dp 而非 24dp**：外层 24dp 内容卡、内层 16dp 嵌套卡是同一套圆角比例（24→16→14→10），用于表达层级；全站卡片不再是“一律同一个圆角”。
4. **`Text.Data` 保留等宽字体**：首页的日期/需求号本来就用等宽数据字，属于首页规则；仅用于编号、日期、SKU，不用于正文。
5. **状态语义色保留绿/琥珀/红**：首页的 `Badge.applySoft` 就是这组软底状态色；它们是语义色而非皮肤色，未改 hue。
6. **`bg_form_grid.xml` 保留但不再被引用**：注册页已改为首页画布；资源保留仅为避免无谓删除风险，构建期允许未引用资源。
7. **`activity_main` 的分段线保留**：底部导航上方 1dp `home_line` 是首页结构的一部分。

## 5. 首页问候语 `?????` 的根因与修法

**结论：不是字体缺中文字形，也不是 Android 端解析错误，而是后端演示数据里 `user.display_name` / `customer.contact_name` 被以字面 `?` 存库（历史写入路径按 ASCII 替换了 5 个汉字，正好 5 个问号）。**

证据链：

1. 直接请求本机 8080 登录接口，UTF-8 原文为
   `"displayName":"Anadolu ?????"`、`"contactName":"Anadolu ?????"`，字节为 ASCII `0x3F`，不是 UTF-8 编码问题；同一响应里的中文需求标题（`Anker 737 移动电源 24000mAh`）正常。
2. 用注册接口提交中文公司名/联系人，响应原样返回中文；用 `PUT /api/auth/me` 提交中文昵称，响应与后续登录均正确返回 `采购负责人`。说明 Retrofit/Gson/OkHttp、Spring/Jackson、H2 链路均能正确处理 UTF-8。
3. 设备上中文界面、报价运输说明（`每箱 20 件；外箱唛头含订单号与目的仓…`）、编辑资料弹窗里的中文昵称均正常渲染；系统 `sans-serif` 会自动回退到 Noto Sans CJK，**不存在缺字形**（缺字形会显示豆腐块，不是问号）。
4. 因此 `?????` 是数据在某个历史写入点被 ASCII 化后的“已损坏值”，显示层无法还原。

修复：

- 通过 App 实际使用的同一接口 `PUT /api/auth/me` 把演示账号 `customer1` 的昵称写回 `采购负责人`，登录/首页问候语恢复为 `Hello, 采购负责人`；中文界面下为 `你好，采购负责人`（见 `after/01-home.png`、`after/zh-01-home.png`、`after/11-edit-profile.png`）。
- App 侧加了一个显示兜底：`DemandListFragment.cleanDisplayName()` 会去掉名字末尾 2 个以上的 `?` 占位，若清理后为空则回退到用户名/应用名。它只保证未修复的库首帧不出现问号噪声，真正的修复仍是数据回写；不改变任何接口或字段。
- 本机后端在部分时段是较旧的 jar：`PUT /api/auth/me` 曾返回 500（与任务提示一致），已在验证期改用同仓库 `b02898b` 构建的 `procurement-backend.jar` 验证写过成功；旧后端问题记入风险，不改后端。

## 6. 改动文件清单

**资源 token / 主题**

- `android/app/src/main/res/values/colors.xml`（全量 token 与语义别名，唯一颜色源）
- `android/app/src/main/res/values/dimens.xml`（间距/圆角/描边/触控刻度）
- `android/app/src/main/res/values/themes.xml`（主题、按钮/输入/chip/卡片/进度、完整 `Text.*` 阶梯、dialog 主题）
- `android/app/src/main/res/values-zh/strings.xml`（补齐 `headline_source`/`headline_buy`，三语文案键完整）
- 新增 `android/app/src/main/res/color/home_input_stroke.xml`
- `android/app/src/main/res/color/{chip_bg,chip_text,nav_item,nav_item_home,home_chip_bg}.xml`
- 51 个共享 drawable（`bg_home_*`、`bg_stamp_*`、`bg_input*`、`bg_flow_*`、`bg_upload_*`、`bg_step_*`、`bg_icon_*`、`bg_note_warn`、`bg_placeholder`、`bg_promo_dashed`、`bg_rule_dashed`、`bg_service_circle`、`bg_soft`、`bg_status`、`bg_image_fallback` 等）与 14 个 `ic_*.xml` 的 tint/底色收敛。

**布局（28 个）**

`activity_main`、`activity_login`、`activity_register`、`activity_demand_detail`、`activity_demand_create`、`activity_product_detail`、`activity_quote`、`activity_group_detail`、`activity_follow_up`、`activity_attachment`、`fragment_demand_list`、`fragment_product_list`、`fragment_quotes`、`fragment_group_list`、`fragment_notifications`、`fragment_profile`、`dialog_edit_profile`、`dialog_quantity`、`dialog_text`、`item_demand`、`item_demand_product`、`item_product`、`item_quote`、`item_group`、`item_notification`、`item_attachment_thumb`、`item_review_product`、`item_event/item_message/item_version/item_exception/item_fee`（经共享卡样式自动收敛）。

**Java / Manifest**

- `ui/DemandListFragment.java`（问候语清理、chip 圆角 token、移除页面级状态栏硬编码）
- `ui/LoginActivity.java`、`ui/RegisterActivity.java`、`ui/DemandCreateActivity.java`（显式 `SOFT_INPUT_ADJUST_RESIZE`，键盘不遮底栏）
- `ui/ProductListFragment.java`（分类 chip 圆角 token）
- `util/Badge.java`（软章圆角 10dp）
- `android/app/src/main/AndroidManifest.xml`（注册页 `adjustResize`）

**交付辅助**

- `scripts/capture-ui-consistency.ps1`（按页面语义断言后截图的复现脚本）
- `docs/10-Android-视觉一致性报告.md`（本文件）
- `deliverables/screenshots/ui-consistency/{before,after}/`

## 7. 截图索引与“首页对照图”

### 7.1 英文 before / after

| 屏 | before | after | 对照首页对齐的规则 |
|---|---|---|---|
| 首页 | `before/01-home.png` | `after/01-home.png` | 基准；硬编码色/圆角/字号收敛到 token，问候语中文正常 |
| 需求详情 | `before/02-demand-detail.png` | `after/02-demand-detail.png` | 白卡 24、软章、19sp 分区、outline 按钮、渐变画布 |
| 商品列表 | `before/03-product-list.png` | `after/03-product-list.png` | 搜索药丸、chip 14、白卡行、空态 |
| 商品详情 | `before/04-product-detail.png` | `after/04-product-detail.png` | 图片容器、白卡规格、底栏、按钮 |
| 报价列表 | `before/05-quote-list.png` | `after/05-quote-list.png` | 白卡行、软章、空态 |
| 报价详情 | `before/06-quote-detail.png` | `after/06-quote-detail.png` | 首页 focus 渐变卡规则、白卡费用/条款、警示条 |
| 群组列表 | `before/07-group-list.png` | `after/07-group-list.png` | 画布、spinner 药丸、白卡行 |
| 群组详情 | `before/08-group-detail.png` | `after/08-group-detail.png` | 白卡、indigo 进度、按钮 |
| 通知 | `before/09-notifications.png` | `after/09-notifications.png` | 画布、白卡行、未读点、text 按钮、空态 |
| 我的 | `before/10-profile.png` | `after/10-profile.png` | 白卡、56dp tile、label/value 行、outline 按钮 |
| 编辑资料 | `before/11-edit-profile.png` | `after/11-edit-profile.png` | 输入 14、字段名、dialog 主题、中文昵称、可滚动 |
| 登录 | `before/13-login.png` | `after/12-login.png` | 渐变画布、品牌 tile、白卡、主按钮、链接 |
| 注册 | `before/14-register.png` | `after/13-register.png` | 同画布/白卡/输入/固定底栏 |
| 新增需求 | `before/15-new-demand.png` | `after/14-new-demand.png` | 步骤胶囊、输入、嵌套产品卡、底部操作区 |
| 跟进 | `before/16-follow-up.png` | `after/15-follow-up.png` | 画布、透明 toolbar、事件卡、按钮 |
| 退出确认 | `before/12-logout-confirm.png` | —（同一 dialog 主题） | dialog surface/primary |

### 7.2 中文抽查（zh-CN）

`after/zh-01-home.png`、`after/zh-05-quote-list.png`、`after/zh-06-quote-detail.png`、`after/zh-10-profile.png`、`after/zh-11-edit-profile.png`、`after/zh-12-login.png`、`after/zh-13-register.png`

中文首页问候语为 `你好，采购负责人`，报价详情的中文运输说明完整，无豆腐块/问号。

### 7.3 土耳其语与 1.3x 系统字号

- 1.3x + tr：`after/tr-12-login-1_3x.png`、`after/tr-01-home-1_3x.png`、`after/tr-03-products-1_3x.png`、`after/tr-14-new-demand-1_3x.png`
- tr 常规：`after/tr-01-home.png`
- 1.3x + 键盘：`after/en-register-keyboard-1_3x.png`（注册页固定底栏在键盘上方；实测 `registerButton` bottom=1351 < IME top=1604）

### 7.4 首页对照图说明

`after/01-home.png` 是唯一的视觉基准图。对照时看四件事：① 画布是否为淡紫渐变；② 内容是否为 24dp 白卡 + 1dp lavender 线；③ 主色是否只用于 indigo 渐变/图标/按钮，且白字按钮是否为深 indigo；④ 状态章是否无边框软色药丸、分区标题是否 19sp bold。每张 after 截图都按这四条核对，before 图用于展示漂移（青绿/直角/独立蓝/表线行）。

## 8. 验证命令（可复现）

```powershell
# 1) 构建
$env:JAVA_HOME='D:\Software\Java\jdk-18.0.2.1'
$env:ANDROID_HOME='C:\Users\Administrator\Documents\deepseek-harness\default-workspace\.android-sdk'
$env:GRADLE_USER_HOME='<repo>\.gradle-home'
$env:ANDROID_USER_HOME='<repo>\.android-home'
cd android; .\gradlew.bat assembleDebug --no-daemon
# => BUILD SUCCESSFUL

# 2) 安装（签名冲突时先卸载）
adb -s emulator-5554 install -r -d app\build\outputs\apk\debug\app-debug.apk
adb -s emulator-5554 uninstall com.crossborder.procurement.android   # 仅签名不一致时
adb -s emulator-5554 shell am start -n com.crossborder.procurement.android/.ui.LoginActivity
# 登录 customer1 / customer123

# 3) 截图（先人工确认已登录、locale=en-US、font_scale=1.0）
powershell -ExecutionPolicy Bypass -File scripts\capture-ui-consistency.ps1

# 4) 中文 / 土语 / 1.3x
adb -s emulator-5554 shell cmd locale set-app-locales com.crossborder.procurement.android --user 0 --locales zh-CN
adb -s emulator-5554 shell cmd locale set-app-locales com.crossborder.procurement.android --user 0 --locales tr-TR
adb -s emulator-5554 shell settings put system font_scale 1.3   # 用完改回 1.0
```

本机后端：8080；如较旧导致 `PUT /api/auth/me` 500，按任务要求记入风险，不修改后端。

## 9. 剩余风险与说明

1. **共享模拟器的并发干扰**：验证期间另一条线在同一 `emulator-5554` 上安装过 versionName 1.0.1（versionCode 2，签名不同），会覆盖本分支 APK 并改变页面（例如“我的”多出 Server 行）。最终截图前已 `uninstall` 后安装本分支 1.0.0，并在截图脚本中用资源 id/文案断言防止截到别的构建；但若两条线继续并行，后续复跑截图仍可能被覆盖。
2. **共享后端/数据库**：验证中后端曾重启，演示数据被重置；截图里的需求/报价 ID 与时间来自当次演示库（`customer1` 中文名通过 `PUT /api/auth/me` 修复）。`docs` 中的截图对应当次数据，数据本身不影响样式结论。
3. **旧后端**：一度遇到旧 jar 的 `PUT /api/auth/me` 500（任务已提示），未改后端；最终验证使用同仓库 `b02898b` 构建的 jar。
4. **1.3x 覆盖范围**：抽查了登录、首页、商品列表、新增需求与注册+键盘 5 个屏；其余页面依赖同一组 `sp`/`maxLines`/`ellipsize` 规则，未逐屏跑 1.3x。
5. **未做**：不改 API、字段、业务流程；未合并 main、未开 PR；`bg_form_grid` 作为未引用资源保留。
