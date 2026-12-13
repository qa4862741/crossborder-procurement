# Android「新增需求」页重做报告

> 分支：`qa4862741/android-add-demand`（HEAD `e27f4dd`，实现提交 `4868dfc`），基于本地 `main`（`eed5972`）。
> Compare：https://github.com/qa4862741/crossborder-procurement/compare/main...qa4862741/android-add-demand
> 参考图：`ref-add-demand-123done.png`（123done 的 Add Product 表单页，1179×1454）。
> 本文第 1 节是施工前的设计计划（`frontend-design` skill 要求），第 2 节起是施工结果与验证。

## 1. 施工前设计计划

### 1.1 参考图到手机的映射

参考图是桌面双栏：左侧竖向步骤栏（`0 General` / `02 Pricing` / `05 Files` / `Settings`），右侧分节表单，每节字段下有一行动作说明，图片是虚线投放框，底部左「Save as draft」右「Next step」。

手机单列不照抄这套骨架，只保留它的信息层级：

| 参考图 | 本页 | 取舍理由 |
|---|---|---|
| `Add Product` + 一行说明 | 顶部标题 `New demand` / `提交需求` + 一行「提交后会发生什么」 | 用户先要知道提交的后果，而不是先看到品牌 |
| 左侧步骤栏 | 删除，改为一个滚动表单的 3 个分节 | 现有 API 没有「暂存草稿 / 分步保存」；每一步其实都在同一份请求里，做成 stepper 是伪流程 |
| 分节标题 + 字段 + 字段下一行说明 | 相同：17sp 分节标题、1dp 细线、字段下 11.5sp helper | 这是参考图最有价值的部分，直接保留 |
| 虚线投放框 + 框下上限说明 | 虚线框（手机上点击选择）+ 说明行 + 缩略图网格 + 单张删除 | 手机没有 drag & drop，点击选择是平台习惯 |
| 左「Save as draft」右「Next step」 | 左「取消」（脏数据二次确认）右「提交需求」 | 当前后端没有草稿接口，不伪造；改为可执行的取消 + 提交 |

### 1.2 Token 复用（不新建皮肤）

全部来自 main 已合并的 Harbour Manifest：

| 角色 | token | 用在本页哪里 |
|---|---|---|
| 主操作/焦点 | `brand #0F5B66` | 提交按钮、输入框聚焦描边、上传图标 |
| 深海墨 | `brand_dark #0A343A` | 分节标题、强调金额/说明 |
| 主色容器 | `brand_soft #E1EDEE` | 上传图标底、提示条底 |
| 舱单纸底 | `background #F1F3ED` | 整页背景 |
| 单据纸 | `surface #FCFCFA` | 输入框、底部操作条 |
| 正文 | `ink #14292C` | 字段值、标题 |
| 次要文字 | `ink_secondary #526064` | 标签、helper、计数 |
| 1dp 表线 | `line #D8DED3` / `line_strong #B7C1B4` | 分节线、底部操作条上边线、虚线框 |
| 封条红 | `red #A83A2C` / `red_soft #F6E3DE` | 校验错误、上传失败态 |

字体：`sans-serif`（标题/正文/按钮）、`sans-serif-condensed`（不新增使用，本页没有金额抬头）、`monospace`（附件计数 `2/9`）。字号：页面标题 24sp、分节标题 17sp、字段标签 11sp、输入 14sp、说明 11.5–12sp、按钮 13.5sp。圆角 2dp，零阴影；触控 ≥48dp；对比度沿用 main 已实测的 ≥4.5:1 组合，不新增颜色对。

### 1.3 布局设计（手机单列）

```
┌────────────────────────────────────────┐
│ ←   New demand                         │  fixed header
│     提交后运营会核对并报价              │
├────────────────────────────────────────┤
│ Products & quantity                    │  scroll
│ ────────────────────────────────────── │
│ Each product becomes its own demand…   │
│ PRODUCT NAME *                         │
│ ┌────────────────────────────────────┐ │
│ │ Ceramic mug                        │ │
│ └────────────────────────────────────┘ │
│ Use the name buyers would search for…  │
│ BRAND              MODEL               │
│ ┌────────────┐     ┌────────────────┐  │
│ │            │     │                │  │
│ └────────────┘     └────────────────┘  │
│ Optional…          Model/material…     │
│ DESCRIPTION *                          │
│ ┌────────────────────────────────────┐ │
│ │                                    │ │
│ └────────────────────────────────────┘ │
│ Usage and must-haves; this drives…     │
│ QUANTITY           UNIT                │
│ ┌────────────┐     ┌────────────────┐  │
│ └────────────┘     └────────────────┘  │
│ How many?          e.g. pcs             │
│ + Add another product                  │
│                                        │
│ Delivery & shipping                    │
│ ────────────────────────────────────── │
│ COUNTRY / CITY / ADDRESS / METHOD      │
│                                        │
│ Images & files                         │
│ ────────────────────────────────────── │
│ ┌ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ┐  │
│ │        [icon] Add photos          │  │  dashed
│ │  JPG PNG WEBP PDF DOCX XLSX PPTX  │  │
│ └ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ┘  │
│ 2 / 9 attached            Add files    │
│ [thumb] [thumb] [pdf]                  │
│ Up to 9 files, 10 MB each              │
│ Submitting creates a demand…           │
├────────────────────────────────────────┤
│ [   Cancel   ]   [   Submit demand   ] │  fixed bar
└────────────────────────────────────────┘
```

- 左对齐；数字/编号用等宽；helper 与字段同左边界。
- 分节之间 28dp + 1dp 线；节内字段 16dp 间距。
- 单一「大声」处：虚线附件框（参考图的签名元素）；其余靠留白、表线、字重。
- 无步骤编号：本页不是流程，3 个分节是内容分组，加 `01/02` 只是装饰。

### 1.4 自检（对照 skill 的「生成式默认」）

| 默认套路 | 本页做法 |
|---|---|
| SaaS 圆角卡片雨 | 无卡片：分节靠 1dp 表线 + 留白，输入框 2dp 直角 |
| 编号步骤条（01/02/03） | 删除；参考图的左侧步骤栏在手机上是伪流程 |
| 全大写小标签 | 字段标签用 11sp medium、句首大写，不 `textAllCaps` |
| 蓝色主色 + 渐变 | 复用码头青；无渐变、无阴影、无装饰插画 |
| 底部双主按钮 | 左取消为 tonal，右提交为唯一 primary |
| 编造「保存草稿」 | 后端无草稿接口 → 取消（脏数据确认）+ 提交，报告写明缺口 |
| 图片上限编造 10 张 | 按接口真实上限 9 个附件 / 单文件 10 MB |

自检结论：去掉产品名后，仍能认出是 RiPick 的舱单单据（表线、2dp 直角、码头青、等宽计数），不是通用表单模板。

## 2. 施工结果

### 2.1 信息结构

```
New demand / 提交需求 + 一行后果说明（运营核对后报价）
├── Products & quantity  产品与数量
│   ├─ Product 1（多产品时才出现的小标题 + 删除）
│   │   产品名称*  → helper
│   │   品牌 / 型号 → 各自 helper
│   │   描述*      → helper
│   │   数量 / 单位 → 各自 helper
│   └─ + Add another product
├── Delivery & shipping  收货与物流
│   └─ 国家/城市、详细地址、出货方式 → 各自 helper
├── Images & files  图片或附件
│   ├─ 虚线点击框（选照片）
│   ├─ 上限说明（9 个 / 10 MB / 支持类型）
│   ├─ 计数 + Add files（PDF/Office）
│   ├─ 缩略图网格（上传中 / 失败重试 / 单张删除）
│   └─ 多产品时：附件仅关联第一个产品
└── 固定底栏：取消（脏数据二次确认） | 提交需求
```

「基本信息」与「产品与数量」没有拆成两个页面级分节：一份需求只有一个产品实体，产品名称/品牌/型号/描述与数量都属于同一产品；拆开会导致多产品时重复整块字段。因此按真实字段组织为「产品与数量 / 收货与物流 / 图片或附件」三节。编辑模式沿用同一结构，标题改「编辑需求」、底栏改「保存修改」，隐藏加产品/删产品。

### 2.2 改动的文件

Java（2）
- `android/app/src/main/java/.../ui/DemandCreateActivity.java`：单列表单、分节校验、附件状态机、编辑模式、脏数据确认；创建/更新请求字段与顺序未改。
- `android/app/src/main/java/.../util/ErrorText.java`：补 `FILE_TOO_LARGE` / `FILE_TYPE_NOT_ALLOWED` / `TOO_MANY_FILES` / `FILE_EMPTY` 的本地化映射（仅客户端文案，无契约变化）。

布局（3）
- `res/layout/activity_demand_create.xml`：整页重写（标题+说明、三节、固定底栏、错误条）。
- `res/layout/item_demand_product.xml`：产品字段块（字段标签 + 输入 + helper）。
- `res/layout/item_attachment_thumb.xml`：新增，3 列缩略图单元（图片/文件徽标、上传态、48dp 删除）。

Drawable（3，新增）
- `bg_upload_scrim.xml`（上传中 90% 纸面遮罩）
- `bg_upload_failed.xml`（封条红失败遮罩）
- `bg_thumb_delete.xml`（48dp 触控内的 32dp 墨色圆盘）

Token / 文案
- `res/values/colors.xml`：仅新增 `surface_scrim #E6FCFCFA`（由 `surface` 派生，用于上传遮罩），没有新色系。
- `res/values/strings.xml`、`values-zh/strings.xml`、`values-tr/strings.xml`：三语同步，各 405 条，新增/改写本页文案。

文档 / 截图（新增）
- `docs/09-Android-新增需求页报告.md`
- `deliverables/screenshots/android-add-demand/`（见第 4 节）

### 2.3 交互与状态

- **校验**：产品名称*、型号*、描述* 必填；数量可空，非空必须是数字（沿用原规则，没有新增业务限制）。错误用 `EditText.setError` 就地标红，同时自动聚焦/滚到第一个错误字段，底部错误条显示「请检查标出的字段」。输入时自动清除该字段错误。
- **附件上限/类型**：按后端真实配置 9 个附件、单文件 10 MB；图片 JPG/PNG/WEBP，文档 PDF/DOCX/XLSX/PPTX。客户端先按大小/类型拦一次，后端再按文件头检测；超限、超类型、超数量都有本地化提示。
- **上传态**：每个缩略图有 `上传中`（纸面遮罩 + spinner）与 `上传失败`（封条红遮罩 + 「点按重试」）两态；失败项可点按重试，也可单张删除；上传进行中禁用选择入口与提交，提交时若仍有上传则提示等待。
- **删除**：缩略图右上角 48dp 删除按钮；删除只从本次提交的附件列表移除。编辑模式下 PUT 的 `attachmentIds` 变短，后端 `sync` 会把被移除附件释放回 TEMP；新建模式下没有 `DELETE /api/attachments`，未提交的 TEMP 上传不会被本次客户端清理（见风险）。
- **键盘**：Activity 保持 `adjustResize`；实测 IME 顶边 1499px，底栏按钮底边 1467px，键盘未遮挡操作条，滚动区自动缩到 1295px。
- **底栏**：左「取消」tonal、右「提交需求」primary，均 52dp 高；点取消/系统返回时，若表单有改动先弹「放弃这份需求？」（继续编辑 / 放弃）。
- **提交/编辑**：创建仍按产品逐条 `POST api/customer/demands`（Idempotency-Key 逻辑不变，多产品仍逐条创建）；编辑仍 `PUT api/customer/demands/{id}` 带 `expectedVersionNo`。提交中按钮改为「提交中…/保存中…」并禁用控件。

### 2.4 设计取舍

| 取舍 | 决定 | 原因 |
|---|---|---|
| 草稿 | 不做「存草稿」，底栏左改为「取消 + 放弃确认」 | 后端只有创建/更新/取消，没有草稿资源；伪造草稿会在重启后丢数据。参考图的 Save as draft 在这里不可兑现。 |
| 步骤栏/编号 | 删除 01–04 步骤条，也不给分节加编号 | 同一份请求一次提交，没有分步保存；编号只会装饰。参考图的左侧步骤栏是桌面导航，不适用于单列。 |
| Review 步 | 删除独立 Review 页与摘要复述 | 所有字段在同一屏可见；原摘要把产品、目的地、附件再抄一遍，是重复信息。提交前提示与「提交后发生什么」放在标题说明和底部说明里。 |
| 附件上限 | 9 个（不是参考图的 10 张） | 后端 `app.upload.max-files: 9`；不写不存在的 10。 |
| 附件预览 | 图片缩略图；PDF/Office 用文件徽标 + 文件名 | 后端只有下载接口，没有 PDF/Office 预览图；不伪造缩略图。 |
| 多产品附件 | 沿用「附件只绑第一个产品」，但在多产品时显式提示 | 现有模型/接口行为如此；不静默误导。 |
| 编辑入口 | 复用同一 Activity，标题/按钮切换 | 保持原有路由与行为，不新增页面。 |

## 3. 验证

### 3.1 构建

```powershell
# 工作区本地 Gradle/Android home（沙箱内，均被 .gitignore 忽略）
$env:GRADLE_USER_HOME = '<worktree>\.gradle-home'
$env:ANDROID_HOME      = 'C:\Users\Administrator\Documents\deepseek-harness\default-workspace\.android-sdk'
$env:ANDROID_SDK_ROOT  = $env:ANDROID_HOME
$env:ANDROID_USER_HOME = '<worktree>\.android-home'
cd android
.\gradlew --offline assembleDebug --no-daemon
```

结果：`BUILD SUCCESSFUL`（最终一次 22s，38 tasks；与本次 UI 改动无关的 `:app:validateSigningDebug` 使用工作区 `.android-home/debug.keystore`）。

```text
git status --short backend   => 空
git diff -- backend          => 空
```

后端、Flyway、API 契约均未改。

### 3.2 模拟器实机验证（AVD `cb_api34`，1080×2400，API 34）

装包：旧包与本次 debug 签名不同，按任务说明 `adb uninstall com.crossborder.procurement.android` 后 `adb install app-debug.apk`，用 `customer1 / customer123` 登录。

| 场景 | 操作 | 结果 |
|---|---|---|
| 新建成功 | 填产品名「Test mug 123done」、型号「350ml ceramic」、描述、1200 pcs、TR / Istanbul / 地址，提交 | Toast 创建成功，回到首页，顶部出现 `DM-20261213-0004`，标题正确；证明字段到 API 的映射未变 |
| 编辑回填 | 打开该需求 → Edit demand | 标题「Edit demand」、字段全部回填、按钮「Save changes」、不显示加/删产品 |
| 必填校验 | 空表单直接提交 | 滚到产品名称、聚焦并标错，底部条显示「Check the highlighted fields.」 |
| 附件成功 | 选 1 张图片 + 1 个 PDF | 计数 `2 / 9 attached`，图片有缩略图，PDF 显示 `PDF` 徽标与文件名 |
| 附件失败 | 上传伪装成 `.pdf` 的纯文本 | 该格显示「Upload failed. Tap to retry.」，底部显示「This file type is not supported.」；单张删除后回到 `2 / 9` |
| 删除 | 点失败项右上角删除 | 只移除该项，计数与列表同步 |
| 放弃确认 | 输入内容后点取消 | 弹出「Discard this demand?」/「Keep editing」/「Discard」 |
| 键盘 | 聚焦描述框 | IME 顶边 1499px，底栏 1330–1467px，未被遮挡；滚动区自动变矮 |
| 多产品 | 点「Add another product」 | 出现 Product 2 块；附件区出现「Attachments are linked to the first product only.」提示 |

### 3.3 语言 / 字号 / 触控 / 对比度

- 三语完整性脚本：默认 en 405 条、zh 405 条、tr 405 条，缺失 0。
- 中文、英文、土耳其语实机截图；土耳其语再叠加系统字体 `1.3x`：标题、分节、字段标签、helper、底栏按钮全部在 1080px 宽内换行，无溢出/截断。
- 触控：按钮 52dp，图标按钮/删除/添加文件 48dp，输入框 minHeight 48dp。
- 对比度（WCAG，实测）：ink/background 13.58、ink_secondary/background 5.84、ink_secondary/surface 6.36、red/red_soft 5.13、brand/surface 7.55、white/brand 7.75、brand_dark/brand_soft 11.21；均 ≥ 4.5:1。

## 4. 截图清单

目录：`deliverables/screenshots/android-add-demand/`（全部 1080×2400 PNG，二进制安全抓取）

| 文件 | 内容 |
|---|---|
| `before-01-add-demand-en.png` | 改版前旧页：4 步步骤条 + 「Add demand」，内容一屏放下（旧页无滚动） |
| `after-01-add-demand-en.png` | 改版后英文首屏：标题 + 后果说明 + 产品与数量分节 |
| `after-02-add-demand-en-scrolled.png` | 英文滚动到底：附件区、提交说明、固定底栏 |
| `after-03-add-demand-en-upload-empty.png` | 上传区空态：虚线框 + 上限说明 + `0 / 9 attached` |
| `after-04-add-demand-en-upload-filled.png` | 上传区有图态：图片缩略图 + PDF 文件徽标 + `2 / 9 attached` |
| `after-05-add-demand-en-keyboard.png` | 描述框聚焦、键盘弹出，底栏仍在键盘上方 |
| `after-06-add-demand-zh.png` | 中文首屏：提交需求 + 说明 + 产品与数量 |
| `after-07-add-demand-tr-font13.png` | 土耳其语 + 1.3x 字体首屏 |
| `after-08-add-demand-tr-font13-scrolled.png` | 土耳其语 + 1.3x 滚动到底：附件区与底栏无溢出 |
| `after-09-add-demand-en-validation.png` | 空表单提交后的必填校验态 |
| `after-11-add-demand-en-edit.png` | 编辑模式：Edit demand / Save changes / 字段回填 |
| `after-12-add-demand-en-upload-failed.png` | 上传失败态：缩略图红罩 + 点按重试 + 底部错误 |
| `after-13-add-demand-en-discard-dialog.png` | 取消时的放弃确认弹窗 |
| `after-14-add-demand-zh-scrolled.png` | 中文滚动到底：附件上限、计数、底栏 |

（说明：旧页内容一屏放下，无法滚动，因此 before 只有一张；旧版的 Files/Review 步骤需要先填字段才能进入，未作为 before 证据。）

## 5. 剩余风险

1. **没有草稿**：底栏左是「取消」，不是「存草稿」；关闭后数据不保留。若产品后续需要草稿，应增加后端 draft 资源与客户端本地暂存，而不是前端伪造。
2. **新建时移除附件只是「不提交」**：TEMP 附件仍留在服务端，当前没有 `DELETE /api/attachments`，也没有周期性清理的客户端可见约定；编辑模式可借助 `sync` 释放。建议后端补删除/清理接口。
3. **附件上限固定为 9 / 10 MB**：与后端配置一致；若后端改配置，客户端常量需同步（代码已注明出处）。
4. **PDF/Office 无缩略图**：仅按文件名/类型列出；需要后端生成预览图才能做视觉缩略。
5. **多产品附件只绑第一个产品**：这是既有模型行为，本页用 helper 明示，但没有改接口；若业务要求每产品独立附件，需要契约变更。
6. **失败提示依赖后端错误码**：已为常见上传错误码补本地化；后端若返回未映射的 code，仍会回退到服务端 message（可能是中文），属既有 ApiCallback 行为。
7. **未验证项**：只在 Pixel 6 / API 34 模拟器验证，未上真机；未做 RTL；未做 2.0x 字体；深色模式项目本身不存在，未新增半套深色。
8. **弹窗风格**：放弃确认使用平台 `AlertDialog`（Material 默认按钮样式），与 Harbour Manifest 的 2dp 直角体系不完全一致；正文页无此问题。若要求全站一致，可换自定义 dialog 布局。
9. **图片文件名**：Android Photo Picker 返回的是媒体库文件名（如 `1000000136.png`），不是用户相册里的可读名；当前直接展示，可读性一般。

