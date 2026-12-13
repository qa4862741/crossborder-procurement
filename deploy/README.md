# RiPick 后端部署手册（Oracle Cloud Always Free ARM）

本目录把 RiPick 的 Spring Boot 后端部署到 **Oracle Cloud Always Free（永久免费）** 的
Ampere A1 ARM 实例上：24/7 在线、H2 文件数据库和附件都落在块存储上、Caddy 自动签发
HTTPS 证书。整条链路不依赖付费服务，也不依赖本机开机。

```
Android App ──HTTPS──> Caddy (443, Let's Encrypt) ──HTTP──> Spring Boot (127.0.0.1:8080)
                                                              ├── /opt/ripick/data     H2 文件库
                                                              └── /opt/ripick/storage  附件
```

## 0. 目录内容

| 文件 | 用途 |
| --- | --- |
| `bootstrap.sh` | Ubuntu 22.04 aarch64 一键脚本：Temurin JDK 17、`ripick` 用户、目录、jar、systemd、Caddy、健康检查。可重复执行 |
| `ripick-backend.service` | systemd unit：`-Xmx2g -Dfile.encoding=UTF-8`，工作目录 `/opt/ripick/app`，数据/附件/端口都指向 `/opt/ripick` |
| `Caddyfile` | Caddy 反代 `127.0.0.1:8080`，用 DuckDNS 域名自动签发 HTTPS |
| `duckdns-update.sh` | 把 DuckDNS 子域名指向当前公网 IP（可选，也可用控制台手动改 A 记录） |
| `ripick.env.example` | 运行时环境变量说明（不要提交真实密钥） |

## 1. 准备：Oracle Cloud 账号

1. 打开 <https://www.oracle.com/cloud/free/> 注册。需要邮箱、手机号和**可验证的信用卡
   （或借记卡）**，通常还会有一次小额预授权（约 1 美元，会退回），用于防滥用。
   - 账单地址、姓名、IP 归属地尽量一致，否则可能被风控拒绝。
   - 注册时选择 **Home Region**，之后 Always Free ARM 实例只能建在该区域（或付费跨区）。
     建议选 `ap-tokyo-1`、`ap-singapore-1`、`eu-frankfurt-1` 等延迟较低的区。
2. 注册完成后进入 **Oracle Cloud Console → Compute → Instances**。

> 本仓库不包含、也不要求任何云平台密钥。账号、SSH key、DuckDNS token 都由 owner 自己保管。

## 2. 创建 Always Free ARM 实例

1. **Create instance**
   - Image: **Ubuntu 22.04**（Canonical Ubuntu 22.04 Minimal 也可）。
   - Shape: **Ampere / VM.Standard.A1.Flex**，`4 OCPU` + `24 GB` 内存（Always Free 上限）。
   - 如果创建时报 **"Out of host capacity"**：
     - 换一个 **Availability Domain**（AD-1/2/3）重试；
     - 把 4 OCPU 暂时拆成 2 台 2 OCPU 小实例，或先创建 1 OCPU/6GB 再在线扩容；
     - 隔几分钟/换时段重试；
     - 把账号升级为 **Pay As You Go**（仍然只在使用超出 Always Free 额度时收费）通常能显著提高
       ARM 容量成功率，升级前请自行确认计费规则。
   - Boot volume：Always Free 共 200 GB 块存储，给这台机器 100–200 GB 即可。
2. **Networking**
   - 选择已有 VCN，或让向导新建 VCN。
   - 勾选 **Assign a public IPv4 address**（App 需要公网访问）。
   - 记下实例的 **Public IP address** 和 **Public subnet**。
3. **SSH keys**
   - 上传自己的公钥，或下载向导生成的私钥。保存好私钥（`chmod 600`）。
4. 创建完成后，在实例详情页确认状态是 **Running**，并记下 Public IP。

### 2.1 放行 OCI 安全列表（Ingress）

实例所在子网的 **Security List → Add Ingress Rules**，至少放行：

| 协议 | 端口 | 来源 | 说明 |
| --- | --- | --- | --- |
| TCP | 22 | 你的公网 IP/32（更安全）或 `0.0.0.0/0` | SSH |
| TCP | 80 | `0.0.0.0/0` | Let's Encrypt HTTP-01 校验，必须 |
| TCP | 443 | `0.0.0.0/0` | HTTPS |

> 不要放行 8080。后端只监听 `127.0.0.1:8080`，由 Caddy 反代。

### 2.2 系统防火墙 ufw

登录服务器后执行（或在 bootstrap 时用 `SETUP_UFW=1`）：

```bash
sudo apt-get update
sudo apt-get install -y ufw
sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw --force enable
sudo ufw status verbose
```

**务必先确认 OCI 安全列表和 ufw 都放行 22 再启用 ufw**，否则可能把自己锁在门外。
Oracle 官方 Ubuntu 镜像通常已预装并放行 22，仍建议核对。

## 3. 配置 DuckDNS 免费域名

1. 用 GitHub/Google 登录 <https://www.duckdns.org>，创建一个子域名，例如
   `ripick`，得到 `ripick.duckdns.org`；页面上的 **token** 就是 API token。
2. 让子域名指向实例公网 IP：
   - 网页上直接填 `current ip` 并 **update ip**；或
   - 在服务器上执行（推荐写进 cron，公网 IP 变化时自动更新）：

```bash
export DUCKDNS_DOMAIN=ripick
export DUCKDNS_TOKEN=你的-token
./duckdns-update.sh

# 验证解析（应返回实例公网 IP）
dig +short ripick.duckdns.org
```

3. DNS 生效后再启动 Caddy，否则 Let's Encrypt 校验会失败。

## 4. 构建并上传后端 jar

在开发机（Windows/macOS/Linux 均可）上：

```bash
cd backend
mvn -DskipTests package
# 产物：backend/target/procurement-backend.jar
```

上传到服务器：

```bash
scp -i ~/.ssh/oracle.key backend/target/procurement-backend.jar ubuntu@<PUBLIC_IP>:/tmp/
```

登录服务器：

```bash
ssh -i ~/.ssh/oracle.key ubuntu@<PUBLIC_IP>
```

把仓库的 `deploy/` 目录也传上去（`scp -r deploy ubuntu@<IP>:/tmp/deploy`），或者直接在
服务器上 `git clone git@github.com:qa4862741/crossborder-procurement.git` 后进入 `deploy/`。

## 5. 一键部署

```bash
cd /tmp/deploy
sudo DUCKDNS_DOMAIN=ripick.duckdns.org \
     ACME_EMAIL=you@example.com \
     DEMO_DATA=true \
     ./bootstrap.sh /tmp/procurement-backend.jar
```

脚本会依次：

1. 安装 `curl/gnupg/ufw` 等基础包；
2. 添加 Adoptium apt 源并安装 **Temurin 17 JDK（arm64）**；
3. 创建系统用户 `ripick`；
4. 创建 `/opt/ripick/{app,data,storage,logs}`；
5. 把 jar 安装为 `/opt/ripick/app/app.jar`；
6. 首次运行生成 `/opt/ripick/app/ripick.env`（随机 `JWT_SECRET`，`0640`）；
7. 安装并 `systemctl enable --now ripick-backend`，等待 `/api/health` 返回 UP；
8. 安装 Caddy，写 `/etc/caddy/Caddyfile` 与 `/etc/caddy/caddy.env`，校验并重启；
9. 可选：`SETUP_UFW=1` 时启用 ufw。

再次执行同一命令即可升级 jar / 重写 unit / 重启服务，**不会删除数据库和附件**。

### 5.1 服务与目录

| 项 | 位置 |
| --- | --- |
| 服务 | `systemctl status ripick-backend` |
| 日志 | `journalctl -u ripick-backend -f`、`/opt/ripick/logs/ripick.log` |
| H2 文件库 | `/opt/ripick/data/procurement.mv.db`（及 `*.trace.db`） |
| 附件 | `/opt/ripick/storage/` |
| 运行时密钥 | `/opt/ripick/app/ripick.env` |
| Caddy 配置 | `/etc/caddy/Caddyfile`、`/etc/caddy/caddy.env` |

## 6. 验证

```bash
# 本机
curl -fsS http://127.0.0.1:8080/api/health        # {"status":"UP",...}

# 公网 + HTTPS（必须 200 且证书有效）
curl -fsS https://ripick.duckdns.org/api/health

# 证书与到期时间
curl -vI https://ripick.duckdns.org/api/health 2>&1 | grep -E 'subject|expire|issuer'

# 演示账号登录（DEMO_DATA=true 且库为空时）
curl -fsS -X POST https://ripick.duckdns.org/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"customer1","password":"customer123"}'
```

Caddy 会自动续期证书（到期前 30 天），前提是 **80/443 一直可达**。

## 7. Android App 指向公网后端

```bash
cd android
./gradlew assembleRelease -PapiBaseUrl=https://ripick.duckdns.org/
# 或 debug 包：
./gradlew assembleDebug -PapiBaseUrl=https://ripick.duckdns.org/
```

- `API_BASE_URL` 由 Gradle `buildConfigField` 注入，`ApiClient` 读取它。
- 不传 `-PapiBaseUrl` 时：debug 默认 `http://10.0.2.2:8080/`（模拟器），release 默认
  `https://procurement.example.com/` 占位地址，发版前必须覆盖。
- **release 包禁止明文 HTTP**（`network_security_config` 默认 `cleartextTrafficPermitted=false`），
  只有 debug 包允许 `http://`，用于模拟器/局域网联调。
- App「我的」页会显示当前后端地址，便于排查。

## 8. 日常运维

### 8.1 更新后端

```bash
scp backend/target/procurement-backend.jar ubuntu@<IP>:/tmp/
ssh ubuntu@<IP> 'cd /tmp/deploy && sudo ./bootstrap.sh /tmp/procurement-backend.jar'
```

只替换 jar 也可手动：`sudo install -o root -g ripick -m 0640 /tmp/jar /opt/ripick/app/app.jar && sudo systemctl restart ripick-backend`。

### 8.2 备份

H2 文件库运行中复制可能不一致，**先停服务再打包**：

```bash
sudo systemctl stop ripick-backend
sudo tar czf /home/ubuntu/ripick-backup-$(date +%F).tar.gz \
    -C /opt/ripick data storage
sudo systemctl start ripick-backend
```

把备份拉到本地：

```bash
scp ubuntu@<IP>:/home/ubuntu/ripick-backup-*.tar.gz ./
```

恢复：停服务 → 解压覆盖 `/opt/ripick/data`、`/opt/ripick/storage` → 启动。

### 8.3 关闭演示数据

首次用 `DEMO_DATA=true` 播种后，把 `/opt/ripick/app/ripick.env` 改成 `DEMO_DATA=false`
并重启。初始化器只在用户表为空时写入，**不会清库**；已有演示账号仍可登录，正式使用前
请通过后台修改密码或新建正式账号。

### 8.4 日志清理

journald 默认会轮转；`/opt/ripick/logs/ripick.log` 可用 logrotate 或
`logging.file.max-history` 控制。空间不足时优先清理该文件。

## 9. Always Free 的坑与风险

| 风险 | 说明与应对 |
| --- | --- |
| 信用卡验证 | 注册必须绑卡并完成小额预授权；账单信息不一致可能被拒。拒绝后换邮箱/网络环境重试，或联系客服 |
| ARM 容量不足 | "Out of host capacity" 很常见。换 AD、拆小规格、错峰重试；升级 Pay As You Go 成功率更高（仍在免费额度内不收费） |
| 空闲回收 | Oracle 会回收长期低负载的 Always Free 计算实例（CPU/网络/内存长期低于阈值）。保持真实流量，或加一个轻量定时健康检查；升级付费账号可避免回收 |
| 公网 IP 计费 | OCI 对公网 IPv4 单独计费，Always Free 一般含少量公网 IP 额度；额外保留 IP、跨区、超出额度的块存储/流量都会产生费用。定期看 **Billing & Cost Management**，只保留一个实例 IP |
| 块存储上限 | Always Free 共 200 GB；boot volume + 备份快照都算在内，别把卷开满 |
| 出站流量 | Always Free 每月 10 TB 出站，个人用量通常远低于上限 |
| 单点故障 | 单实例无冗余；H2 文件库不是高可用方案。定期备份，重要数据可再导出 |
| HTTPS 依赖 80/443 | Let's Encrypt HTTP-01 需要 80 可达；若只开 443，需改用 DNS-01（DuckDNS 支持，但配置更复杂） |
| 数据持久性 | 终止实例会连同 boot volume 一起删除（除非保留卷）；删除前先备份 |
| 安全 | 不要提交 `ripick.env`、DuckDNS token、SSH 私钥；生产环境关闭 `DEMO_DATA`、及时改默认密码 |

## 10. 常见问题

| 现象 | 排查 |
| --- | --- |
| `bootstrap.sh` 报非 aarch64 | 确认实例 shape 是 `VM.Standard.A1.Flex`；本脚本只面向 ARM |
| `systemctl status` 失败 | `journalctl -u ripick-backend -n 100 --no-pager`；常见是 jar 路径、`ripick.env` 权限、端口占用 |
| `/api/health` 本地不通 | `ss -lntp \| grep 8080`；确认 `SERVER_ADDRESS=127.0.0.1` 且服务已启动 |
| `https://域名` 502 | Caddy 已启动但后端没起来；先验证 `curl http://127.0.0.1:8080/api/health` |
| 证书签发失败 | `journalctl -u caddy -n 100`；检查 DuckDNS A 记录、80 端口、OCI 安全列表 |
| App 连不上 | App「我的」页确认地址；release 不允许 `http://`；模拟器访问宿主机用 `10.0.2.2` |
| 数据库锁/损坏 | 停服务后备份，检查磁盘空间；H2 只允许单进程访问同一文件 |

## 11. 变更记录

- 新增 `H2_DATA_DIR`、`SERVER_ADDRESS`、`H2_CONSOLE_ENABLED`、`DEMO_DATA` 可配置项，默认值保持本地开发行为。
- 数据目录、附件目录、端口不再依赖进程工作目录；生产 unit 显式指向 `/opt/ripick`。
- App 的 `API_BASE_URL` 支持 `-PapiBaseUrl=` 覆盖，release 禁止明文 HTTP。
