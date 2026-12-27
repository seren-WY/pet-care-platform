# 宠物上门喂养与代遛服务预约平台

后端使用 JDK 17、Spring Boot 4、MyBatis-Plus 和 MySQL 8，前端使用 Vue 3、Element Plus 和 ECharts。

## 启动和升级

1. 新建空库 `pet_care` 时执行根目录 `schema.sql`。该文件会重建 15 张基础表，仅预置两种服务类型，不含用户、凭证或订单数据。已有库请跳过。
2. 对已有库升级时执行 `src/main/resources/workflow.sql`。该脚本补充交接核验、服务照片、凭证查看、异常处理和报告确认记录，以及擅长标签、首次介入、重新派单关联和站内通知。若连接账号可以建表，后端首次启动会自动补齐。新增的宠物种类字段在具有 ALTER 权限时会自动补齐。若运行账号只有读写权限，先由数据库管理员检查 `SHOW COLUMNS FROM pet LIKE 'custom_type'`，仅在缺少此列时执行 `ALTER TABLE pet ADD COLUMN custom_type VARCHAR(20) NULL AFTER type`。请勿在已有库重新执行 `schema.sql`。
3. 在 IDE 运行配置中设置 `SPRING_DATASOURCE_PASSWORD`，按需设置 `SPRING_DATASOURCE_URL` 和 `SPRING_DATASOURCE_USERNAME`。运行 `PetCareBackendApplication`，默认端口为 8080。
4. 在 `frontend` 下运行 `npm ci` 和 `npm run dev`，访问 [爪伴](http://localhost:5173/)。
5. 管理员由项目维护者在目标库预置。公开注册只接受宠主和宠托师。宠托师提交实名后，由管理员在审核中心审核。实名按联调约定更新状态，不连接外部核验系统。

## 联调要点

[接口清单与状态说明](API.md) 记录全部 43 条接口、请求方式、字段和角色。

登录结果仍在 `data` 中返回用户信息，并带有 `token`。除登录、注册与读取服务分类外，使用 `Authorization: Bearer <token>`。令牌只在应用内存中保存，退出、重启或 12 小时后需重新登录。已有测试账号首次成功登录时将旧密码迁移为带盐摘要。请使用虚拟数据。

| 操作 | 请求 |
| --- | --- |
| 本人资料、标签、退出 | GET /api/auth/me，POST /api/auth/tags 提交字符串数组，POST /api/auth/logout |
| 档案 | GET /api/pet/list?ownerId=…，POST /api/pet，POST /api/pet/edit，POST /api/pet/remove |
| 用户审核与派单 | GET /api/admin/users，增加 approved=true 可筛选已通过的宠托师。POST /api/admin/assign 提交 orderId 和 sitterId |
| 服务说明 | POST /api/service-type/description 提交 id 和 description |
| 交接 | POST /api/handover/check 提交 SAME 或 DIFFERENT、照片数据 URL 和差异说明。POST /api/handover/confirm 提交 orderId、ownerId 和 confirm=true |
| 凭证 | POST /api/credential/view 提交 orderId。仅接单人核验通过后在有效时间内可见，管理员在订单详情查看访问日志 |
| 服务照片 | POST /api/service-record/photos 使用 multipart，字段为 orderId、sitterId 和多个 files。按订单替换，上传成功后再结束服务 |
| 报告 | finish 自动生成报告和评分。原 generate 接口可安全重试。confirm=false 必填 remark，管理员处理后再次由宠主确认 |
| 异常 | handle 保留 result 参数。L2 的 action 为 RESUME 或 CLOSE，L3 为 CLOSE 或 REASSIGN。重新派单保留原订单记录并新建待接订单 |
| 取消申请 | 管理员的审核接口读取 JSON，普通审核入口读取查询参数，两者共用同一审核逻辑 |

## 数据库与报告撰写口径

项目有 23 张业务表，基础结构见 [schema.sql](schema.sql) 的 15 张表，其余 8 张见 [workflow.sql](src/main/resources/workflow.sql)。已有数据库按上文的升级步骤操作。数据库设计、接口设计和测试章节可按下表核对，实际接口共 43 条。

| 需求 | 数据表及记录用途 |
| --- | --- |
| FR-01 账号与标签 | `user` 保存角色和审核状态，`sitter_tag`、`sitter_tag_rel` 保存标签及宠托师关联 |
| FR-02～05 档案与预约 | `pet` 保存档案，`health_snapshot` 固定下单时的健康信息，`service_type` 定义服务类型和最低时长，`service_order` 记录每次预约 |
| FR-06～08 凭证、交接和履约 | `access_credential` 与 `credential_view_log` 分别记录凭证和成功查看行为，`handover_check` 记录交接核验与差异确认，`service_record` 和 `service_photo` 保存签到、签退与服务照片 |
| FR-09～10 报告与评分 | `service_report`、`service_check_record`、`report_confirmation` 保存报告、分项得分与确认记录，`order_notice` 保存站内通知及各条已读时间 |
| FR-11 异常处置 | `exception_report`、`exception_intervention`、`exception_resolution` 分别记录上报、首次介入和办结。报告异议也走此处置流程，统计分级时只计算 L1～L3 |
| FR-12～13 退单和评价 | `cancel_apply` 记录申请及审核，`order_reissue` 关联原单和新单，`evaluation` 保存文字与两项星级。基础库保留 `settlement` 表，报告确认时更新 `service_order.settle_status`，无在线支付 |
| FR-14～15 后台和统计 | 直接查询上述表。L3 平均首次响应按上报到首次介入的分钟数计算，已介入且尚未办结也计入。缺少首次介入时间的记录不参与平均 |

### 第五章实现与第六章测试可核对的边界

| 场景 | 当前实现与预期结果 |
| --- | --- |
| 派单 | 普通单默认等待 30 分钟，可通过 `PETCARE_DISPATCH_MINUTES` 配置。退单审核通过或 L3 处置选择重派时，原单保留，另建可立即派单的新单。排除上一位接单人 |
| 入户凭证 | 先完成交接。预约前 30 分钟起可查看。尚未签到时按预约时间加最低时长再加 30 分钟截止。服务进行中按实际签退确定失效时间，签退满 30 分钟或订单取消即失效。每次成功查看单独记录 |
| 签到与照片时间 | 签到在预约时间前后 30 分钟内，且所有照片的服务器上传时间都在预约前 30 分钟至预约时间加最低时长再加 30 分钟之间，时间项才得分。两端均包含。超窗签到会提示，可选择继续 |
| 可信度 | 照片至少 3 张、时间达标、有效时长达标、必检项全部完成各得 25 分，低于 60 分进入抽查。有效时长按签退减签到再扣除异常暂停时间，取完整分钟。上门喂养至少 20 分钟，代遛至少 30 分钟 |
| 异常与通知 | L1 只记录。L2 暂停服务并通知所有管理员，提示 30 分钟内介入。L3 挂起服务，同时通知宠主和所有管理员。每位收件人的未读状态独立保存在 `order_notice` 中。处置后解除紧急置顶。点击某条通知并成功打开订单才标记该条已读。直接查看订单或读取失败不改变通知状态 |

普通单的等待时长、照片数量门槛、每项分值及低分阈值是项目实现取值。测试和答辩可直接对照 [接口清单](API.md)、[评分代码](src/main/java/com/petcare/service/Scoring.java) 与 [回归测试](frontend/tests/integration.mjs)。
