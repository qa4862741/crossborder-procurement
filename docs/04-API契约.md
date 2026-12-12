# API 契约（P0）

Base URL：`http://<host>:8080`
认证：`Authorization: Bearer <JWT>`；客户接口需 `CUSTOMER` 角色，运营接口需 `OPERATOR/ADMIN`。
幂等：写操作支持 `Idempotency-Key` 请求头（需求创建、报价接受、拼单参与）；同一键重试返回同一结果。

## 1. 认证

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login` | `{username,password}` → `{token,tokenType,expiresInSeconds,user,customer}` |
| POST | `/api/auth/register` | `{companyName,contactName,username,password,country,contactChannel,timezone}` → 同上，自动登录 |
| GET | `/api/auth/me` | 当前账号与客户主体 |
| POST | `/api/auth/logout` | 客户端丢弃 token；无服务端会话 |

账号停用后 JWT 每次请求校验账号/主体状态，立即失效。

## 2. 客户接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/customer/demands?status=&page=&size=` | 仅返回归属自身的数据 |
| POST | `/api/customer/demands` | 创建需求；至少图片或文字说明；返回完整详情 |
| GET | `/api/customer/demands/{id}` | 需求详情、版本、消息、附件、报价、可执行动作 |
| PUT | `/api/customer/demands/{id}` | 生成需求新版本；需 `expectedVersionNo`；撤回旧报价 |
| POST | `/api/customer/demands/{id}/messages` | 补充信息 `{content}` |
| POST | `/api/customer/demands/{id}/cancel` | 接受前取消 `{reason}`；招募中会同步退出拼单 |
| GET | `/api/customer/quotes/{id}` | 报价版本与费用边界；状态为 `ACCEPTED` 时额外返回 `shippingStandard`（说明 + 附件元数据/下载地址），其它状态为 `null` |
| POST | `/api/customer/quotes/{id}/accept` | `{versionNo,expectedDemandVersionNo}`；生成确认与跟进单 |
| POST | `/api/customer/quotes/{id}/request-adjustment` | `{note}`；撤回当前报价并转运营 |
| POST | `/api/customer/quotes/{id}/decline` | `{reason?}`；转未成交关闭 |
| GET | `/api/customer/products?q=&category=&page=&size=` | 已发布商品；支持名称/品牌/SKU/分类模糊查询 |
| GET | `/api/customer/products/categories` | 已发布商品的分类列表 |
| GET | `/api/customer/products/{id}` | 商品详情；草稿/已下架返回 404 |
| GET | `/api/customer/group-buys?status=` | 已发布拼单；含自身数量/状态，不含其他客户身份 |
| GET | `/api/customer/group-buys/{id}` | 团条款、总量、自身参与、可执行动作 |
| POST | `/api/customer/group-buys/{id}/participate` | `{quantity,demandId?}`；无需求时自动创建绑定需求 |
| PUT | `/api/customer/group-buys/{id}/participations/{pid}` | `{quantity,expectedVersion}`；生成需求新版本 |
| DELETE | `/api/customer/group-buys/{id}/participations/{pid}` | 截止前退出 |
| GET | `/api/customer/follow-ups` | 跟进单列表 |
| GET | `/api/customer/follow-ups/{id}` | 阶段、快照、事件、异常 |
| GET/POST | `/api/customer/exceptions` | 异常/取消申请 |
| GET | `/api/customer/exceptions/{id}` | 异常详情 |
| POST | `/api/customer/exceptions/{id}/feedback` | `{decision,feedback}` 接受/拒绝方案 |
| GET | `/api/notifications?unreadOnly=&page=&size=` | 平台内通知（客户/运营通用） |
| GET | `/api/notifications/unread-count` | 未读数 |
| POST | `/api/notifications/{id}/read` | 标记已读 |
| POST | `/api/notifications/read-all` | 全部已读 |
| POST | `/api/attachments` | multipart `file`；JPG/PNG/WEBP/PDF/DOCX/XLSX/PPTX；≤10MB；服务端校验真实类型 |
| GET | `/api/attachments/{id}` | 鉴权下载；非公开地址 |

## 3. 运营接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/workbench` | 待补充、待报价、待核实、待截止、异常计数与清单 |
| GET | `/api/admin/metrics` | 试点指标口径 |
| GET | `/api/admin/demands?status=&q=` | 需求列表 |
| GET | `/api/admin/demands/{id}` | 需求 + 客户 + 内部货源 + 政策状态 |
| POST | `/api/admin/demands/{id}/request-info` | 要求补充（对客可见） |
| POST | `/api/admin/demands/{id}/notes` | 内部备注（不对客） |
| PUT | `/api/admin/demands/{id}/sourcing` | 内部货源/成本/MOQ/核实记录 |
| POST | `/api/admin/demands/{id}/quotes` | 创建报价草稿 |
| PUT | `/api/admin/quotes/{id}` | 修改草稿 |
| POST | `/api/admin/quotes/{id}/publish` | 发布；旧版替代；校验费用/有效期/需求完整性 |
| POST | `/api/admin/quotes/{id}/withdraw` | `{reason}` 撤回未接受报价 |
| GET | `/api/admin/quotes/{id}` | 报价详情；含 `shippingStandard`（运营始终可见，未上传为 `null`） |
| PUT | `/api/admin/quotes/{id}/shipping-standard` | 创建/替换出货标准 `{note,attachmentIds}`；仅 `ACCEPTED` 报价可写；附件先经 `POST /api/attachments` 上传；旧附件取消勾选即从标准移除 |
| GET | `/api/admin/products?status=&q=` | 商品列表（含草稿/已下架） |
| POST | `/api/admin/products` | 新建商品草稿 |
| PUT | `/api/admin/products/{id}` | 编辑商品（下架商品不可编辑） |
| POST | `/api/admin/products/{id}/publish` | 发布商品；客户端可见 |
| POST | `/api/admin/products/{id}/archive` | 下架商品；客户端立即隐藏 |
| GET | `/api/admin/group-buys?status=&q=` | 拼单列表 |
| POST | `/api/admin/group-buys` | 建团草稿 |
| PUT | `/api/admin/group-buys/{id}` | 仅草稿可改；发布后不可覆盖 |
| POST | `/api/admin/group-buys/{id}/publish` | 发布招募 |
| POST | `/api/admin/group-buys/{id}/cancel` | `{reason}` |
| POST | `/api/admin/group-buys/{id}/close` | 到点后冻结（定时任务也会执行） |
| POST | `/api/admin/group-buys/{id}/result` | `{formed,reason}`；成团生成每客户跟进单 |
| POST | `/api/admin/group-buys/{id}/participations/{pid}/approve-withdrawal` | `{reason,quantity?}`；截止后获准撤回，重算有效量 |
| GET | `/api/admin/follow-ups?stage=&q=` | 跟进单列表 |
| GET | `/api/admin/follow-ups/{id}` | 跟进详情 |
| POST | `/api/admin/follow-ups/{id}/release` | `{paymentVerified,goodsLocked,procurementReleased,note}` |
| POST | `/api/admin/follow-ups/{id}/start-procurement` | 前置条件 + 采购政策校验 |
| POST | `/api/admin/follow-ups/{id}/qc` | `{result:PASS/FAIL,note,attachmentId}` |
| POST | `/api/admin/follow-ups/{id}/ship` | `{carrier,trackingNo,shippedAt,note}`；需品控通过 |
| POST | `/api/admin/follow-ups/{id}/deliver` | `{note}` |
| POST | `/api/admin/follow-ups/{id}/close` | `{note}` |
| POST | `/api/admin/follow-ups/{id}/cancel` | `{reason}` |
| GET/POST | `/api/admin/exceptions` | 异常列表/代客登记 |
| POST | `/api/admin/exceptions/{id}/resolve` | `{solution,resolution,changedTerms,status}` |
| GET/POST | `/api/admin/customers` | 客户主体 |
| POST | `/api/admin/customers/{id}/status` | `{status,reason}` |
| GET/POST | `/api/admin/users` | 账号 |
| POST | `/api/admin/users/{id}/status` | 停用/启用 |
| POST | `/api/admin/users/{id}/reset-password` | `{password}` |
| GET/PUT | `/api/admin/settings` | 采购政策等 |
| GET | `/api/admin/audit-logs?objectType=&objectId=&action=` | 审计 |

## 4. 错误格式

```json
{
  "code": "MOQ_NOT_MET",
  "message": "当前数量未达到直接采购 MOQ 100.00 pcs，请参与拼单或调整数量",
  "fieldErrors": {"quantity": "数量必须大于 0"},
  "path": "/api/customer/quotes/1/accept",
  "timestamp": "2026-12-05T11:00:00Z"
}
```

常用状态码：`400` 参数、`401` 未登录、`403` 无权限、`404` 不存在/越权（不泄露）、`409` 状态冲突/并发、`422` 业务规则不满足、`500` 未预期错误。

关键业务码：`STALE_VERSION`、`STALE_DEMAND_VERSION`、`DEMAND_CHANGED`、`QUOTE_SUPERSEDED`、`QUOTE_EXPIRED`、`QUOTE_FEES_UNVERIFIED`、`QUOTE_NOT_ACCEPTED`、`MOQ_NOT_MET`、`GROUP_DEADLINE_REACHED`、`PROCUREMENT_POLICY_NOT_CONFIGURED`、`QC_NOT_PASSED`、`GROUP_PAUSED`、`IDEMPOTENCY_IN_PROGRESS`。

出货标准响应示例（客户 `ACCEPTED` 报价）：

```json
{
  "id": 1,
  "quoteId": 10,
  "note": "每箱 20 件，外箱唛头含订单号与目的仓",
  "uploadedBy": 2,
  "uploadedByName": "operator",
  "uploadedAt": "2026-12-05T11:00:00Z",
  "updatedAt": "2026-12-05T11:00:00Z",
  "attachments": [
    {"id": 21, "fileName": "packing-standard.pdf", "contentType": "application/pdf",
     "sizeBytes": 10240, "url": "/api/attachments/21"}
  ]
}
```

## 5. 主要枚举

- 需求：`SUBMITTED, NEED_INFO, PROCESSING, QUOTED, GROUP_INTENT, INTENT_CONFIRMED, FOLLOW_UP, COMPLETED, CANCELLED, CLOSED_LOST`
- 报价/版本：`DRAFT, SENT, ACCEPTED, EXPIRED, WITHDRAWN, SUPERSEDED`
- 拼单：`DRAFT, RECRUITING, CLOSED_PENDING_VERIFICATION, FORMED, FAILED, CANCELLED`
- 参与：`ACTIVE, WITHDRAWN, CANCELLED, WITHDRAWN_AFTER_FREEZE, CLOSED`
- 跟进：`PENDING_VERIFICATION, PROCUREMENT, QC, SHIPPING, DELIVERED, CLOSED, CANCELLED`
- 异常：`OPEN, IN_PROGRESS, RESOLVED`
