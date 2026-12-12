# 锐采 RiPick — 交付说明 / Delivery Notes

## 文件

| 文件 | 说明 | SHA-256 |
|---|---|---|
| `RiPick-1.0.0-debug.apk` | Android 客户端（A+B 改版 + 多产品需求 + 品牌 + 手填快递方式 + Quote 栏目 + 客户注册，debug 签名） | `73988D796A7CE0C2CE79D16E842697CFC65583F8A3F683280DE5E83371A779B2` |
| `procurement-backend-0.1.0.jar` | Java 后台（含品牌 V7、快递方式 V6、客户注册、商品目录、文件附件与 Web 运营后台） | `645A9DAC0566ABC6E75F73CE4EDFD32473FA5479F1B8B70DB1C0B51D0801838F` |
| `crossborder-procurement-src.zip` | 完整源码、文档与截图 | `9D34687353FBEA1B41A1E8C7788F5CE4E4D77885B9723A80126D8022878A9EB2` |
| `RiPick-模块功能说明书-更新版.docx` | 按模块整理的功能说明与 26 张运行截图（27 页，含注册与最新 UI） | `67D760B67C23DD27CDEDAD147FBD3B4406F170FC54CD1E9C3F8DB78E42E1A2E0` |

## 启动后台

```bash
java -jar procurement-backend-0.1.0.jar
```

默认 H2 演示库（首次启动自动建表并写入演示数据）。运营后台：<http://localhost:8080/admin/>。

生产使用 MySQL：

```bash
java -jar procurement-backend-0.1.0.jar --spring.profiles.active=mysql
```

环境变量：`DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER`、`DB_PASSWORD`、`JWT_SECRET`（≥32 字节）、`STORAGE_DIR`、`DEMO_DATA=false`。

## 安装 Android

```bash
adb install -r RiPick-1.0.0-debug.apk
```

- 模拟器服务器地址：`http://10.0.2.2:8080/`
- 真机：登录页填写与手机同一网络的电脑地址，如 `http://192.168.1.10:8080/`
- 演示客户账号：`customer1 / customer123`、`customer2 / customer123`

## 运营账号

`operator / operator123`（采购运营）、`admin / admin123`（管理员）。
生产环境请立即修改密码，并关闭 `DEMO_DATA`。

## 验证状态

- 后端 19 个集成测试：`Tests run: 19, Failures: 0, Errors: 0`
- APK：`assembleDebug` 构建成功，minSdk 24 / targetSdk 34
- 运营后台：Chrome 真实渲染截图见 `docs/screenshots/`
- Android：Android 14（API 34）模拟器实机运行；按参考图重做首页/商品目录/商品详情，登录、需求、报价、跟进、拼单、文件附件均已验证，截图见 `docs/screenshots/android-*.png`
- 附件：上传、鉴权下载、跨客户拒绝、匿名拒绝已实测
- 端到端：登录、需求、报价接受、跟进、拼单冻结/成团、采购政策门禁已实测

## 注意

- debug APK 仅用于验收/试用；上架需配置 release 签名与 HTTPS 域名。
- 未决业务政策（D05/D06 等）在“系统设置”确认前，系统会阻止采购推进，这是产品要求而非缺陷。
- 详细架构、API、验收映射见源码目录 `docs/` 与 `README.md`。
