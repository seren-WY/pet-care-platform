# 爪伴前后端接口约定

开发时由 Vite 代理到本机 8080。以下路径都带有公共前缀 `/api`，表内省略该前缀。除标有“公开”的请求外，均需发送 `Authorization: Bearer <token>`。使用登录返回的实际账号 ID 和查询得到的业务 ID。角色由服务器校验。退出或服务重启后需重新登录。

返回格式为 `{code, msg, data}`。客户端同时检查 HTTP 状态和业务码，`code=200` 表示成功。请求参数默认使用 JSON，标明“查询”的字段需写在 URL 查询串中。时间采用本地日期时间，例如 `2026-12-30T10:00:00`。

## 账号、档案与服务

| 方法 | 路径 | 调用方 | 参数或返回值 |
| --- | --- | --- | --- |
| POST | /auth/register | 公开 | username、password、phone、role。角色可选 PET_OWNER、SITTER |
| POST | /auth/login | 公开 | username、password。返回用户资料、role 和 token，支持预置 ADMIN 账号 |
| GET | /auth/me | 本人 | 返回实名、审核、标签等资料 |
| POST | /auth/real-name/{userId} | 本人 | 按项目约定确认实名状态 |
| POST | /auth/tags | 宠托师 | 预设或自定义标签的字符串数组，每项 1 至 20 字，去重后最多 10 项，空数组清空 |
| POST | /auth/logout | 本人 | 注销当前登录 |
| POST | /pet | 宠主 | ownerId、name、type（CAT、DOG 或 OTHER）、customType（OTHER 必填，最多 20 字）、age、isTimid、isAggressive、medicationNote（喂养要求）、allergyNote（备注） |
| GET | /pet/list | 宠主 | 查询 ownerId |
| POST | /pet/edit | 宠主 | 宠物 id 及新建档案的字段 |
| POST | /pet/remove | 宠主 | id、ownerId。已关联订单的档案保留 |
| GET | /service-type/list | 公开 | 返回 id、name、description、minDuration |
| POST | /service-type/description | 管理员 | id、description |

## 下单、交接与服务

| 方法 | 路径 | 调用方 | 参数或返回值 |
| --- | --- | --- | --- |
| POST | /order | 宠主 | ownerId、serviceTypeId、petId、appointmentTime、accessMethod（KEY 或 PASSWORD）、amount（30、40、50、60、70、80 元中选一）、mentalState、skinWound、vomitDiarrhea、medicationRecord |
| GET | /order/{id} | 订单相关方 | 返回 serverTime，根据权限返回交接、健康快照、异常、审核及重派关联。大厅展示简要信息 |
| GET | /order/list | 宠托师、管理员 | 宠托师可见待接及本人订单，管理员可见全部 |
| GET | /order/owner/{ownerId} | 宠主 | 我的订单 |
| POST | /order/{id}/accept | 宠托师 | 查询 sitterId。需实名且资质审核通过 |
| POST | /order/{id}/cancel-free | 宠主 | 仅 PENDING_ACCEPT 可直接取消 |
| POST | /admin/assign | 管理员 | orderId、sitterId。普通订单下单后默认 30 分钟到 acceptDeadline 后可派单，重派单可直接派给其他符合条件的宠托师 |
| POST | /handover/check | 接单人 | orderId、sitterId、checkResult（SAME 或 DIFFERENT）、photoUrl（图片数据 URL）、diffDescription（差异必填） |
| POST | /handover/confirm | 宠主 | orderId、ownerId、confirm=true。差异确认后才能继续 |
| POST | /credential/view | 接单人 | orderId。返回 code、validFrom、validUntil、serverTime，每次成功查看留痕 |
| POST | /service-record/{orderId}/start | 接单人 | 查询 sitterId。服务中订单详情返回有效秒数 activeSeconds |
| POST | /service-record/photos | 接单人 | multipart/form-data 提交 orderId、sitterId、多个 files。整批替换 |
| POST | /service-record/finish | 接单人 | orderId、sitterId、photoCount、checklistJson、remark。签退、报告和评分在同一事务中提交 |

订单状态 CREDENTIAL_ACTIVE 表示已通过交接。仅临时密码订单有凭证。订单详情的 credentialStatus 为 PENDING、ACTIVE、USED 或 EXPIRED。接单人核验通过后在有效时间内可查看，差异待确认、服务暂停、取消审核期间均不可查看。首次查看变为 USED，时段内可重复查看。

详情和查看接口共用一个时间判断。credentialFrom 为预约时间前 30 分钟。签到前 credentialUntil 为预约时间加最低时长再加 30 分钟。服务中尚未签退时 credentialUntil 为空，签退后按实际签退时间加 30 分钟计算。达到截止时刻即失效，取消立即撤销。查看接口中的 validUntil 在进行中限制本次显示，前端显示密码最长 30 秒。明文只由查看接口返回。

## 报告、评价与通知

| 方法 | 路径 | 调用方 | 参数或返回值 |
| --- | --- | --- | --- |
| POST | /report/generate | 接单人 | 兼容旧客户端，与结束服务同一请求体。已有报告可重试读取 |
| GET | /report/order/{orderId} | 订单相关方 | 报告、照片、异常记录、评分及各规则结果 |
| POST | /report/confirm | 宠主 | orderId、confirm、remark。提出异议时 confirm=false，说明必填 |
| POST | /evaluation | 宠主 | orderId、ownerId、sitterId、content、attitudeScore、completionScore |
| GET | /notices | 本人 | 返回 id、orderId、kind、message、createdAt、urgent。仅挂起或正在处理的 L3 通知 urgent=1 并优先返回，同级按编号降序排列 |
| POST | /notices/{id}/read | 本人 | 仅标记指定 id 的本人通知为已读。重复调用不影响同一订单的其他消息 |

checklistJson 为布尔值对象序列化后的字符串。喂养项目为 feed、water、litter、window，代遛项目为 leash、outdoor、water、litter、window。照片至少 3 张、签到与照片均在时间窗内、达到最低有效时长、必检项全部完成各得 25 分。低于 60 分进入抽查列表。服务器使用签到至签退的秒数扣除异常暂停时间，按完整分钟计入报告。客户端提供的 duration 不参与计分。签到时间按预约前后 30 分钟判断，最早和最晚照片上传时间也需符合[评分与时间规则](README.md#数据库与报告撰写口径)。

## 异常、退单与后台

| 方法 | 路径 | 调用方 | 参数或返回值 |
| --- | --- | --- | --- |
| POST | /exception/report | 接单人 | orderId、sitterId、level（L1、L2、L3）、description |
| POST | /exception/{id}/intervene | 管理员 | 记录首次介入人和时间，重复介入保留首次时间 |
| POST | /exception/{id}/handle | 管理员 | 查询 result 和可选 action。L2 可 RESUME 或 CLOSE，L3 可 CLOSE 或 REASSIGN，异议处理后交回宠主确认 |
| POST | /cancel-apply | 宠主、接单人 | orderId、applyUserId、applyRole、reason |
| POST | /cancel-apply/{id}/audit | 管理员 | **查询** pass、remark、可选 reassign |
| POST | /admin/cancel-applies/{id}/audit | 管理员 | **JSON** 提交 pass、remark、可选 reassign |
| GET | /admin/cancel-applies | 管理员 | 按时间倒序返回申请记录 |
| GET | /admin/exceptions | 管理员 | 返回异常记录和处理进度，包括 handlerId、startedAt、resolvedAt |
| GET | /admin/low-score-orders | 管理员 | 低分订单及分数 |
| GET | /admin/users | 管理员 | 可选查询 approved=true 筛选已审核且实名的宠托师 |
| POST | /admin/users/{id}/audit | 管理员 | 查询 auditStatus（0 待审核、1 通过、2 驳回） |
| GET | /stats/overview | 管理员 | 订单趋势、履约评分分布、异常分布、L3 首次响应时长等 |

- L1 只记录。上报 L2 时，每个 ADMIN 账号收到一条站内通知。上报 L3 时，订单宠主和每个 ADMIN 账号各收到一条。通知与异常记录在同一事务内写入，未读列表和已读状态按收件人独立维护。
- L2、L3 的处理流程为 OPEN → PROCESSING → CLOSED。旧客户端直接提交处理结果时会同时记录首次介入。看板的 avgL3ResponseTime 取上报到首次介入的平均分钟数，包含已介入未办结事件，历史缺失首次介入时间的记录不参与计算。
- 审核仅在通过宠托师退单时可设 reassign=true，默认关闭。L3 处置选择 REASSIGN 也会生成新单。原单关闭并保留证据，新单沿用健康快照和服务条件，原预约时间已过时以重派时间为准。密码重新生成。原单的 replacementOrderId 和新单的 originalOrderId 可相互追溯。管理员详情中的 previousSitterId 用于排除上一位接单人。
