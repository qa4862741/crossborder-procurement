# 锐采 RiPick — 跨境代采询报价与拼单平台

依据《跨境代采平台_产品需求文档_V0.1》交付的 P0 可运行实现。产品中文名 **锐采**，英文名 **RiPick**：

- **Java 后台**：Spring Boot 3.3、Java 17、Spring Security + JWT、JPA、Flyway、MySQL 8 / H2
- **Web 运营后台**：同仓库静态 SPA（原生 HTML/CSS/JS，无构建步骤）
- **Android 客户端**：Java + XML、Material 3、Retrofit、英文 / 土耳其语
- **商品目录（P1 新增）**：运营后台发布/下架商品，客户端列表、分类筛选、搜索与商品详情
- **多产品需求**：一次填写多个产品，每个产品包含名称、品牌、型号、数量、单位和描述，未填品牌时默认为 No Brand；每个产品生成独立需求、报价、MOQ 和跟进；拼单多产品下一阶段
- **快递方式**：需求版本中由客户手填快递/货运服务名称（如 DHL、FedEx），后台需求详情同步展示
- **需求附件**：提交需求时可上传图片、PDF、DOCX、XLSX、PPTX（单文件 ≤10MB，服务端校验真实类型）
- **客户注册**：登录页可自助创建企业账号，注册成功后自动登录
- **自动化验收**：19 个接口级集成测试，覆盖注册、询报价、拼单截止、隐私、采购放行、商品发布可见性与 DOCX 附件

## 1. 目录

```
crossborder-procurement/
├─ backend/                 Spring Boot 服务 + 运营后台静态资源
│  ├─ src/main/java/com/crossborder/procurement/
│  ├─ src/main/resources/db/migration/     Flyway 迁移（MySQL/H2 兼容）
│  ├─ src/main/resources/static/admin/     运营后台
│  └─ src/test/java/                       集成测试
├─ android/                 原生 Android 工程
├─ docs/                    架构、API、验收映射
├─ scripts/                 启动脚本
├─ docker-compose.yml       MySQL 8 + 后端镜像
└─ README.md
```

## 2. 快速启动（演示，H2）

前置：JDK 17+、Maven 3.9+。

```bash
cd backend
mvn spring-boot:run
```

默认 `h2` profile，数据库文件位于 `backend/data/`，附件位于 `backend/storage/`，并自动初始化演示数据。

| 入口 | 地址 |
|---|---|
| 运营后台 | http://localhost:8080/admin/ |
| 健康检查 | http://localhost:8080/api/health |
| H2 控制台 | http://localhost:8080/h2-console （JDBC URL: `jdbc:h2:file:./data/procurement`） |

演示账号：

| 账号 | 密码 | 角色 |
|---|---|---|
| `admin` | `admin123` | 管理员 |
| `operator` | `operator123` | 采购运营 |
| `customer1` | `customer123` | 客户（Anadolu Elektronik） |
| `customer2` | `customer123` | 客户（Bosphorus Mobile） |

> 演示数据只在 `app.demo.enabled=true` 时初始化；生产环境关闭。

## 3. MySQL 8 启动

```bash
docker compose up -d mysql
cd backend
mvn package -DskipTests
java -jar target/procurement-backend.jar --spring.profiles.active=mysql
```

环境变量：`DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER`、`DB_PASSWORD`、`JWT_SECRET`、`STORAGE_DIR`、`DEMO_DATA`。

生产必须替换 `JWT_SECRET`（至少 32 字节），并通过 HTTPS 反向代理暴露接口。

## 4. Android 客户端

前置：JDK 17+、Android SDK（compileSdk 34）、Gradle 8.8（工程含 wrapper）。

```bash
cd android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

构建产物：`android/app/build/outputs/apk/debug/app-debug.apk`（本次已构建，约 8MB；debug 签名，可直接侧载测试）。

### 本机已配置的 Android 模拟器

- AVD：`cb_api34`（Android 14 / API 34 / x86_64 / Pixel 6，2GB 数据分区）
- AVD 路径：`.android-avd\cb_api34.avd`
- 启动：`scripts\run-android-emulator.cmd`
- 安装并打开：`scripts\install-android-apk.cmd`
- 已用该模拟器完成登录、需求列表、报价接受、跟进、拼单参与的实机验证（截图见下方）。

> 当前无硬件显卡直通，使用 `swiftshader_indirect` 软件渲染；首次启动/截图较慢属正常现象。

- 模拟器默认访问 `http://10.0.2.2:8080/`。
- 真机在登录页“Server address”填写局域网/公网地址（如 `http://192.168.1.10:8080/`）。
- 发布版 `release` 的默认地址在 `app/build.gradle` 中改为 HTTPS 域名。
- 界面语言：英文（默认）+ 土耳其语；运营后台中文。

功能：登录、需求提交（含图片）、需求详情与补充、报价查看/接受/要求调整/放弃、拼单参与/改量/退出、跟进与品控/物流查看、异常与取消申请、通知与待办。

## 5. 测试与验收

```bash
cd backend
mvn test
```

22 个测试全部通过（H2 内存库、MockMvc）：

```
Tests run: 22, Failures: 0, Errors: 0, Skipped: 0
```

覆盖 AC01–AC05、AC07、AC09–AC12、AC17、AC19、AC22、AC26、AC29、AC30，客户注册与登录，商品草稿隐藏 / 发布可见 / 下架隐藏，DOCX 附件上传并绑定需求，以及「谈妥后运营上传出货标准 → 客户报价详情可见并下载、未接受不可上传、跨客户 404、附件替换/删除」；逐条映射见 [docs/03-验收映射.md](docs/03-验收映射.md)。

## 6. 关键产品规则落点

| 规则 | 实现 |
|---|---|
| 数据隔离 | 所有客户入口经 `AccessService` 校验主体归属；附件下载同样鉴权；越权返回 404 |
| 需求版本 | 修改规格/数量/目的地生成 `demand_version`，并撤回已发出报价 |
| 报价版本 | 发出即快照；新版本替代旧版；已接受不可覆盖；有效期以服务端时刻判断 |
| 正式/预算 | 必要费用未核实只能保存为预算估算，不能发布可接受正式报价 |
| 意向确认 | 幂等键 + 行锁 + 唯一约束；双击/重试只生成一个确认和一张跟进单 |
| 拼单冻结 | 服务端截止时刻严格判断；到点拒绝参与/改量/退出并冻结快照 |
| 达标 ≠ 成团 | `moq_reached` 仅为数量标记；运营核实后才 `FORMED/FAILED` |
| 截止后撤回 | 冻结快照不变；按获准撤回量重算 `current_effective_qty`，低于 MOQ 暂停整批采购 |
| 采购放行 | 未配置采购政策、核款/锁货/放行条件未满足时禁止进入采购处理 |
| 品控 | 不合格自动生成质量异常并禁止发运 |
| 资金边界 | 不扣款、不放账、不垫资、不生成赊购额度；页面状态不代表银行到账 |
| 审计与通知 | 关键动作写 `audit_log`；通知失败不回滚业务，通知可重试 |
| 商品目录 | 仅 `PUBLISHED` 商品对客户可见；参考价/MOQ 明确标注，不替代正式报价；图片鉴权访问 |

## 7. 待决策项（D01–D12）

PRD 的未决事项集中在 `system_setting`，未确认时相关动作被禁止：

- `procurement.policy.configured`（D05/D06）：默认 `false`，运营后台“系统设置”中确认后才允许采购放行。
- 币种、费用口径、有效期、MOQ、拼单步长/最小量等按每个报价/团条款录入，不设隐式默认。
- 多语言、通知渠道、多国家、会员收费等 P1/D02/D11/D12 项未实现，避免以默认值代替业务决定。

## 8. 已知边界

- 支付、退款、银行核款均为人工记录，无在线收付款/退款接口。
- 通知仅平台内；邮件/短信/IM 未接入（D02/P1）。
- 首版不支持部分发货、分批交付、部分取消；发生该情况走异常人工处理。
- 运营数据范围首版为全量（D08 可后续细化）。
- 附件为本地受控存储；生产建议替换为对象存储并保留鉴权下载。
- 客户端界面与常见错误码已英/土双语；运营生成的报价/通知正文目前为中文（D02 语言责任确认后再统一翻译策略）。

## 9. 界面预览

### Android 客户端（A+B 视觉改版，Android 14 模拟器实机运行）

按参考图重做首页：品牌栏 + 通知、超大标题与包裹插画、胶囊搜索、蓝色询价主推卡、四宫格服务入口、状态筛选和需求列表；商品目录为双列大图卡；详情页使用沉浸式大图与固定底部报价栏。整体采用浅蓝底、RiPick 蓝和青柠强调色。

| 需求首页 | 商品目录 |
|---|---|
| ![Android 需求首页](docs/screenshots/android-redesign-demands.png) | ![Android 商品目录](docs/screenshots/android-redesign-products.png) |

| 商品详情 | 拼单详情 |
|---|---|
| ![Android 商品详情](docs/screenshots/android-redesign-product-detail.png) | ![Android 拼单详情](docs/screenshots/android-redesign-groups.png) |

| 需求附件 |
|---|
| ![Android 需求附件](docs/screenshots/android-demand-file.png) |

设计 token 与改版范围见 [docs/06-界面改版说明.md](docs/06-界面改版说明.md)。

### Web 商品管理

![运营商品管理](docs/screenshots/admin-products.png)

![新建商品](docs/screenshots/admin-product-editor.png)

### Web 运营后台

![运营工作台](docs/screenshots/admin-workbench.png)

![采购需求](docs/screenshots/admin-demands.png)

![需求与报价](docs/screenshots/admin-demand-detail-bottom.png)

## 10. 文档

- [架构与范围](docs/01-架构与范围.md)
- [数据模型](docs/02-数据模型.md)
- [验收映射](docs/03-验收映射.md)
- [API 契约](docs/04-API契约.md)
- [部署与运维](docs/05-部署与运维.md)
