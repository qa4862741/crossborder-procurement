# 报价出货标准 — 实现与验收报告

## 1. 交付位置

- 分支：`qa4862741/quote-shipping-standard`（本地 worktree）
- commit：`b458e18 feat: add shipping standard for accepted quotes`、`94e71c7 docs: add shipping standard implementation report`，以及本报告后续截图/验证更新
- 合并：已本地 fast-forward 合并到 `main`
- PR：未创建。`gh auth status` 返回未登录，`origin` 为 SSH 地址且本机无可用凭据，因此按任务要求保留本地提交，未强推 main。
- 基线：`88e673e Initial commit: RiPick cross-border procurement platform`

## 2. 实现摘要

### 后端

- 新增 `quote_shipping_standard`（Flyway `V8__quote_shipping_standard.sql`），与 `quote` 一对一：`quote_id` 唯一，`note` 可空，`uploaded_by` / `uploaded_by_name`、`created_at`（首次上传）、`updated_at`（最近更新）。
- 附件复用现有 `attachment.owner_type/owner_id` 机制，新增枚举 `QUOTE_SHIPPING_STANDARD`，`owner_id = quote_shipping_standard.id`，不新增关联表。
- `QuoteShippingStandardService.save`：仅 `ACCEPTED` 报价可写，否则 `422 QUOTE_NOT_ACCEPTED`；同一报价重复保存即更新；`AttachmentService.sync` 支持新增/保留/移除附件（移除的附件释放回 `TEMP`）；同事务写审计 `QUOTE_SHIPPING_STANDARD_SAVE`（`object_type=QUOTE`，`object_id=quoteId`）。
- 查询：并入现有 `GET /api/admin/quotes/{id}` 返回体（`shippingStandard`，运营始终可见）；未单独新增运营 GET 接口。写接口为 `PUT /api/admin/quotes/{id}/shipping-standard`。
- 客户：`GET /api/customer/quotes/{id}` 仅在报价属于当前客户且状态为 `ACCEPTED` 时返回 `shippingStandard`；其他状态字段被 Jackson `non_null` 策略省略。附件下载沿用 `GET /api/attachments/{id}`，跨客户 404。
- `DemandAssembler` 的客户需求详情同样按 `ACCEPTED` 门控，运营需求详情不受影响。

### 运营后台

- 报价详情页（需求详情内）在 `ACCEPTED` 时新增「出货标准」区块：说明、附件下载链接、上传人、首次上传/更新时间，以及「上传/修改出货标准」按钮。
- 弹窗支持说明、多文件上传、勾选保留/移除已有附件；保存后 `route()` 刷新，重新展示当前内容；无构建步骤，沿用原生静态 SPA。

### Android

- 报价详情页新增「出货标准」卡片：说明、附件列表、上传人/更新时间；点击附件复用 `AttachmentActivity` 打开；仅 `ACCEPTED` 且后端返回时显示。
- 新增 `Models.ShippingStandard` 与 `QuoteDetail.shippingStandard`。
- 文案新增 English 默认值与 `values-tr` 土耳其语，共 4 条。
- 仓库基线中 `android/.../data/` 被 `.gitignore` 的 `**/data/` 误忽略，导致缺少 `ApiClient/ApiService/ApiCallback/SessionManager`、`assembleDebug` 无法编译。本次把忽略规则收敛为 `backend/data/`、`backend/storage/`，并补齐该 data 层源码；这是 Android 编译通过的必要修复。

## 3. 验证证据

### 后端测试

执行（沙箱把 `~/.m2` 设为不可写，故把本地仓库指向工作区副本；Maven/Surefire 逻辑与 `mvn test` 相同）：

```bash
cd backend
mvn -Dmaven.repo.local=../.m2repo -Duser.home=.. test
```

结果：

```text
Tests run: 22, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

新增集成测试（`PlatformFlowTest`）：

- `shippingStandardIsVisibleAndDownloadableAfterAcceptance`：运营上传 → 运营详情可见 → 客户报价详情可见 → 客户下载附件 200 → 另一客户下载 404 / 读取报价 404。
- `shippingStandardCannotBeUploadedBeforeAcceptance`：`SENT` 报价上传返回 `422 QUOTE_NOT_ACCEPTED`，客户详情无 `shippingStandard`。
- `shippingStandardCanBeReplacedAndAttachmentsRemoved`：替换附件后只剩新附件；传空列表后附件清空。
- 原有 19 个测试全部保持通过。

### Flyway / H2

- 测试启动日志：`Successfully applied 8 migrations to schema "public", now at version v8`（V8 = quote shipping standard）。
- 实体映射在 `spring.jpa.hibernate.ddl-auto=validate` 下通过，说明 H2 自动建表成功。

### 运营后台页面实测

已用 headless Chrome 实际登录运营后台（`operator/operator123`）、打开 `#/demands/5`、点击「修改出货标准」、填写说明并上传 `product-2.png`、保存，随后 `Page.reload` 刷新，页面文本同时包含说明、上传人「采购运营」和附件名 `product-2.png`。

截图：`docs/screenshots/admin-quote-shipping-standard.png`

手工复现步骤（本地 H2）：

1. `cd backend && mvn spring-boot:run`，访问 `http://localhost:8080/admin/`。
2. 使用 `operator / operator123` 登录，进入「采购需求」→ 已接受报价的需求详情。
3. 在「报价」卡片底部「出货标准」区块点击「上传出货标准」/「修改出货标准」。
4. 填写说明，选择一个附件，点击「保存出货标准」。
5. 页面自动刷新，展示说明、附件链接、上传人与首次上传/更新时间。

### 端到端接口实测

在 18080 端口运行最新后端，完整走通：客户建需求 → 运营报价并发布 → 客户接受 → 运营 `POST /api/attachments` 上传 PNG → `PUT /api/admin/quotes/{id}/shipping-standard` → 运营/客户 GET 均返回 `shippingStandard`：

- 客户下载附件：HTTP 200，10971 bytes。
- 另一客户下载同一附件：HTTP 404。
- 另一客户访问该报价：HTTP 404。
- 中文说明与上传人经 UTF-8 文件校验正常。

### Android 编译

执行（本机 Android SDK 为 API 34 / build-tools 34.0.0，Gradle 使用工程 wrapper）：

```bash
cd android
./gradlew assembleDebug
```

结果：`BUILD SUCCESSFUL in 42s`，38 tasks。

产物：

- `android/app/build/outputs/apk/debug/app-debug.apk`
- 大小 8,166,076 bytes（7.79 MB）
- SHA256 `C42C692004A736F94BB566B5222128CD81D915F3ED42366F0EFD582EE2CD16B7`

说明：本机 `~/.gradle` 与 `~/.android` 在沙箱中不可写，验证时使用工作区内的 `GRADLE_USER_HOME` / `ANDROID_USER_HOME` 与已安装 Android SDK；同时把 wrapper 从 8.9 对齐到本机已有缓存的 8.8（AGP 8.5.2 兼容）。

### 模拟器部署验证

已在运行中的 Android 14（API 34）模拟器上：

1. 停掉旧后端进程，从合并后的代码启动新后端：`java -jar backend/target/procurement-backend.jar`，8080 健康检查返回 `UP`。
2. `adb install` 重新安装本次构建的 `app-debug.apk`。
3. 启动 App，以 `customer1 / customer123` 登录。
4. 打开已接受报价的「Shipping standard demo」需求 → View quotation。
5. 报价详情页显示「Shipping standard」区块：中文说明、`product-1.png` / `product-2.png` 两个可点击附件，以及 `Uploaded by 采购运营 Selin · 12 Dec 2026 17:45`。

截图：[android-quote-shipping-standard.png](screenshots/android-quote-shipping-standard.png)

## 4. 改动文件

```
.gitignore
README.md
android/app/src/main/java/com/crossborder/procurement/android/data/ApiCallback.java        (恢复)
android/app/src/main/java/com/crossborder/procurement/android/data/ApiClient.java          (恢复)
android/app/src/main/java/com/crossborder/procurement/android/data/ApiService.java         (恢复)
android/app/src/main/java/com/crossborder/procurement/android/data/SessionManager.java     (恢复)
android/app/src/main/java/com/crossborder/procurement/android/model/Models.java
android/app/src/main/java/com/crossborder/procurement/android/ui/QuoteActivity.java
android/app/src/main/res/layout/activity_quote.xml
android/app/src/main/res/values-tr/strings.xml
android/app/src/main/res/values/strings.xml
android/gradle/wrapper/gradle-wrapper.properties
backend/src/main/java/com/crossborder/procurement/domain/QuoteShippingStandard.java
backend/src/main/java/com/crossborder/procurement/domain/enums/AttachmentOwnerType.java
backend/src/main/java/com/crossborder/procurement/repo/QuoteShippingStandardRepository.java
backend/src/main/java/com/crossborder/procurement/service/AttachmentService.java
backend/src/main/java/com/crossborder/procurement/service/DemandAssembler.java
backend/src/main/java/com/crossborder/procurement/service/QuoteAssembler.java
backend/src/main/java/com/crossborder/procurement/service/QuoteService.java
backend/src/main/java/com/crossborder/procurement/service/QuoteShippingStandardService.java
backend/src/main/java/com/crossborder/procurement/web/AdminController.java
backend/src/main/java/com/crossborder/procurement/web/dto/QuoteDtos.java
backend/src/main/resources/db/migration/V8__quote_shipping_standard.sql
backend/src/main/resources/static/admin/app.js
backend/src/test/java/com/crossborder/procurement/PlatformFlowTest.java
docs/02-数据模型.md
docs/03-验收映射.md
docs/04-API契约.md
docs/screenshots/admin-quote-shipping-standard.png
```

## 5. 产品决策/假设（按最小可用实现）

- 仅 `ACCEPTED` 后允许上传；接受前不预填、不展示，避免把出货标准变成报价前承诺。
- 一个报价只保留一份当前标准，不实现多版本历史；重复保存覆盖说明与附件集合。
- `uploaded_by/uploaded_by_name` 取最近一次保存的运营账号；`created_at` 保留首次上传时间，`updated_at` 为最近更新时间。
- 运营侧查询并入 `GET /api/admin/quotes/{id}`，未额外提供运营 GET 接口。
- 移除附件采用「释放回 `TEMP`」而非删除文件，保持与现有附件机制一致，且允许后续重新绑定。

## 6. 未完成/待办

- 已在本地 fast-forward 合并到 `main`；未推送远程、未开 PR：本机 `gh auth status` 未登录，SSH 推送凭据不可用。
- Android 已在模拟器上安装并验证报价详情出货标准；后端从合并后的代码构建并部署在 8080（H2 demo 数据）。
- 后端沙箱内 `mvn test` 需显式指定可写的 `maven.repo.local`；在正常开发机上可直接 `cd backend && mvn test`。
