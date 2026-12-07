# schema.md — 智选报价云数据模型与接口契约

| 项目 | 内容 |
| --- | --- |
| 文档版本 | v1.5 |
| 编写日期 | 2026-12-07 |
| 文档定位 | 数据库结构与接口的唯一依据 |
| 关联文档 | `spec.md`（产品行为）、`tech.md`（技术规范）、`tasks.md`（任务）、`agent.md`（协作规则） |

> 效力说明：表结构、字段、枚举、接口路径、入参/出参以本文件为准。`reference_files/docs/开发文档.md` 中的 DDL 与接口为初稿，若与本文件冲突，以本文件为准；变更必须走评审并更新版本号。

---

## 1. 数据库规范

| 项 | 约定 |
| --- | --- |
| 数据库 | MySQL 8.4，InnoDB |
| 字符集 | `utf8mb4`，排序规则 `utf8mb4_0900_ai_ci` |
| 主键 | `BIGINT AUTO_INCREMENT`，字段名 `id` |
| 金额 | `DECIMAL(12,2)`，禁止 `FLOAT/DOUBLE` |
| 折扣/税率 | `DECIMAL(4,3)` |
| 时间 | `DATETIME`，应用时区 `Asia/Shanghai` |
| 布尔 | `TINYINT`，0/1 |
| 软删除 | `deleted TINYINT NOT NULL DEFAULT 0` |
| 外键 | 不建物理外键，应用层校验 |
| 命名 | 表/字段 snake_case；索引 `idx_`；唯一索引 `uk_` |
| JSON | 仅用于快照、参数、检索证据等弱结构化数据 |
| 事务 | 见第 6 章事务边界 |

---

## 2. 枚举字典

| 枚举组 | 值 | 说明 |
| --- | --- | --- |
| 角色 `role` | `CUSTOMER` / `SALES` / `MANAGER` / `ADMIN` / `VIEWER` | 客户/销售/主管/管理员/只读访客 |
| 用户状态 | `0` 禁用 / `1` 启用 | `sys_user.status` |
| 商品状态 | `0` 下架 / `1` 上架 | `product.status` |
| 报价状态 | `DRAFT` / `PENDING` / `APPROVED` / `REJECTED` / `TIMEOUT` / `CONVERTED` / `EXPIRED` | 见状态机 |
| 订单状态 | `PENDING` / `CONFIRMED` / `SHIPPED` / `COMPLETED` / `CANCELLED` | 见状态机 |
| 审批动作 | `PENDING` / `APPROVED` / `REJECTED` / `TIMEOUT` | 审批任务 |
| 审批流状态 | `PENDING` / `APPROVED` / `REJECTED` / `TIMEOUT` | 审批流实例 |
| 版本类型 | `MANUAL` / `SUBMIT` / `APPROVE` / `CONVERT` | 手动/提交/通过/转单 |
| 客户等级 | `A` / `B` / `C` | 重点/普通/潜在 |
| 商机阶段 | `INITIAL` / `NEED_CONFIRMED` / `QUOTING` / `WON` / `LOST` | 初步接触/需求确认/报价中/赢单/输单 |
| 跟进类型 | `PHONE` / `VISIT` / `WECHAT` / `EMAIL` / `OTHER` | 电话/拜访/微信/邮件/其他 |
| 通知类型 | `APPROVAL_TODO` / `APPROVAL_RESULT` / `SYSTEM` | 待审批/审批结果/系统 |
| 知识来源 | `PRODUCT` / `MANUAL` / `FAQ` / `QUOTE` | 商品/手册/FAQ/历史报价 |
| 知识状态 | `PENDING` / `INDEXING` / `READY` / `FAILED` | 待索引/索引中/可用/失败 |
| 评测类别 | `EXACT_MODEL` / `FUZZY_NEED` / `BUDGET` / `COMBO` / `NO_MATCH` | 明确型号/模糊需求/预算/组合/无匹配 |
| 评测难度 | `EASY` / `MEDIUM` / `HARD` | 难度 |
| bad case 状态 | `OPEN` / `PROCESSING` / `RESOLVED` / `IGNORED` | 待处理/处理中/已解决/忽略 |
| AI 角色 | `user` / `assistant` / `system` | 会话消息 |
| AI 阶段 | `parse` / `clarify` / `retrieve` / `compose` / `validate` / `done` / `error` | 流式阶段 |
| 分享状态 | `0` 失效 / `1` 有效 | `quotation_share.status` |

---

## 3. 实体关系

```mermaid
erDiagram
    SYS_USER ||--o{ QUOTATION : owns
    SYS_USER ||--o{ CUSTOMER : owns
    SYS_USER ||--o{ NOTIFICATION : receives
    SYS_ROLE ||--o{ SYS_USER : assigns
    SYS_ROLE ||--o{ SYS_ROLE_PERMISSION : has
    SYS_PERMISSION ||--o{ SYS_ROLE_PERMISSION : grants

    CUSTOMER ||--o{ QUOTATION : has
    CUSTOMER ||--o{ OPPORTUNITY : has
    CUSTOMER ||--o{ FOLLOW_UP : records

    PRODUCT_CATEGORY ||--o{ PRODUCT : contains
    PRODUCT ||--o{ PRODUCT_PRICE_TIER : has
    PRODUCT ||--o{ PRODUCT_PRICE_HISTORY : logs
    PRODUCT ||--o{ QUOTATION_ITEM : referenced

    QUOTATION ||--|{ QUOTATION_ITEM : contains
    QUOTATION ||--o{ QUOTATION_VERSION : snapshots
    QUOTATION ||--o{ QUOTATION_SHARE : shares
    QUOTATION ||--o| APPROVAL_FLOW : triggers
    APPROVAL_FLOW ||--|{ APPROVAL_TASK : steps

    QUOTATION ||--o| BIZ_ORDER : converts
    BIZ_ORDER ||--|{ BIZ_ORDER_ITEM : contains

    AI_CONVERSATION ||--|{ AI_MESSAGE : contains
    AI_KB_DOC ||--|{ AI_KB_CHUNK : splits
    AI_EVAL_CASE ||--o{ AI_EVAL_RUN : evaluates
```

关系说明：

- `quotation.customer_id → customer.id`
- `quotation.opportunity_id → opportunity.id`（可空）
- `quotation.owner_id → sys_user.id`
- `quotation_item.quotation_id → quotation.id`
- `quotation_item.product_id → product.id`
- `quotation_version.quotation_id → quotation.id`
- `quotation_share.quotation_id → quotation.id`
- `approval_flow.biz_id → quotation.id`（`biz_type='QUOTATION'`）
- `approval_task.flow_id → approval_flow.id`；`approver_id → sys_user.id`
- `biz_order.quotation_id → quotation.id`；`quotation_version_id → quotation_version.id`
- `biz_order_item.order_id → biz_order.id`
- `customer.owner_id → sys_user.id`
- `follow_up.customer_id → customer.id`；`user_id → sys_user.id`
- `opportunity.customer_id → customer.id`；`owner_id → sys_user.id`
- `product.category_id → product_category.id`
- `product_price_tier.product_id → product.id`
- `ai_message.conversation_id → ai_conversation.id`
- `ai_kb_chunk.doc_id → ai_kb_doc.id`

---

## 4. 表结构

### 4.1 系统（6 张）

#### 4.1.1 `sys_user`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `username` | VARCHAR(64) | 否 | — | 账号，唯一 |
| `password` | VARCHAR(100) | 否 | — | BCrypt 哈希 |
| `name` | VARCHAR(64) | 否 | — | 姓名 |
| `phone` | VARCHAR(20) | 是 | NULL | 手机号 |
| `role_code` | VARCHAR(16) | 否 | `CUSTOMER` | 角色码 |
| `status` | TINYINT | 否 | 1 | 0 禁用 / 1 启用 |
| `last_login_at` | DATETIME | 是 | NULL | 最后登录时间 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | TINYINT | 否 | 0 | 软删除 |

索引：`uk_sys_user_username(username)`、`idx_sys_user_role_status(role_code, status)`。

#### 4.1.2 `sys_role`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `code` | VARCHAR(16) | 否 | — | 角色码，唯一 |
| `name` | VARCHAR(32) | 否 | — | 角色名称 |
| `description` | VARCHAR(255) | 是 | NULL | 描述 |
| `status` | TINYINT | 否 | 1 | 0 禁用 / 1 启用 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`uk_sys_role_code(code)`。

#### 4.1.3 `sys_permission`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `code` | VARCHAR(64) | 否 | — | 权限码，如 `quotation:create`，唯一 |
| `name` | VARCHAR(64) | 否 | — | 权限名称 |
| `type` | VARCHAR(16) | 否 | `API` | `MENU` / `BUTTON` / `API` |
| `parent_id` | BIGINT | 否 | 0 | 父级 ID，0 为根 |
| `path` | VARCHAR(128) | 是 | NULL | 前端路由或资源路径 |
| `sort` | INT | 否 | 0 | 排序 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`uk_sys_permission_code(code)`、`idx_sys_permission_parent(parent_id)`。

#### 4.1.4 `sys_role_permission`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `role_code` | VARCHAR(16) | 否 | — | 角色码 |
| `permission_id` | BIGINT | 否 | — | 权限 ID |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`uk_sys_role_permission(role_code, permission_id)`。

#### 4.1.5 `sys_dict`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `dict_type` | VARCHAR(64) | 否 | — | 字典类型，如 `product_unit` |
| `dict_key` | VARCHAR(64) | 否 | — | 字典键 |
| `dict_label` | VARCHAR(128) | 否 | — | 展示文案 |
| `sort` | INT | 否 | 0 | 排序 |
| `status` | TINYINT | 否 | 1 | 0 禁用 / 1 启用 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`uk_sys_dict_type_key(dict_type, dict_key)`。

#### 4.1.6 `sys_operation_log`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `user_id` | BIGINT | 是 | NULL | 操作用户 |
| `username` | VARCHAR(64) | 是 | NULL | 账号快照 |
| `module` | VARCHAR(64) | 否 | — | 模块 |
| `action` | VARCHAR(64) | 否 | — | 动作 |
| `method` | VARCHAR(8) | 否 | — | HTTP 方法 |
| `path` | VARCHAR(255) | 否 | — | 请求路径 |
| `params` | TEXT | 是 | NULL | 参数摘要（脱敏、截断 2000 字） |
| `ip` | VARCHAR(64) | 是 | NULL | 客户端 IP |
| `cost_ms` | INT | 否 | 0 | 耗时 |
| `result_code` | INT | 否 | 1 | 业务码 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_sys_log_user_created(user_id, created_at)`、`idx_sys_log_module_created(module, created_at)`。

### 4.2 商品（4 张）

#### 4.2.1 `product_category`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `parent_id` | BIGINT | 否 | 0 | 父级，0 为根 |
| `name` | VARCHAR(64) | 否 | — | 分类名称 |
| `sort` | INT | 否 | 0 | 排序 |
| `status` | TINYINT | 否 | 1 | 0 禁用 / 1 启用 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | TINYINT | 否 | 0 | 软删除 |

索引：`uk_product_category_parent_name(parent_id, name)`、`idx_product_category_parent(parent_id)`。

#### 4.2.2 `product`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `code` | VARCHAR(64) | 否 | — | 商品编码，唯一 |
| `category_id` | BIGINT | 否 | — | 分类 ID |
| `name` | VARCHAR(128) | 否 | — | 商品名称 |
| `unit` | VARCHAR(16) | 否 | `套` | 单位 |
| `base_price` | DECIMAL(12,2) | 否 | — | 基础价 |
| `cost_price` | DECIMAL(12,2) | 是 | NULL | 成本价，仅管理端可见 |
| `params` | JSON | 是 | NULL | 参数键值对 |
| `tags` | VARCHAR(255) | 是 | NULL | 卖点标签，逗号分隔 |
| `description` | TEXT | 是 | NULL | 描述，供 AI 检索 |
| `image_url` | VARCHAR(512) | 是 | NULL | 主图 URL |
| `min_qty` | INT | 否 | 1 | 最小购买量 |
| `max_qty` | INT | 是 | NULL | 最大购买量，NULL 不限 |
| `status` | TINYINT | 否 | 1 | 0 下架 / 1 上架 |
| `version` | INT | 否 | 1 | 价格版本号，每次改价 +1 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | TINYINT | 否 | 0 | 软删除 |

索引：`uk_product_code(code)`、`idx_product_category_status(category_id, status)`。

#### 4.2.3 `product_price_tier`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `product_id` | BIGINT | 否 | — | 商品 ID |
| `min_qty` | INT | 否 | — | 区间起始（含） |
| `max_qty` | INT | 是 | NULL | 区间结束（含），NULL 表示以上 |
| `price` | DECIMAL(12,2) | 否 | — | 阶梯单价 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`uk_price_tier_product_min(product_id, min_qty)`、`idx_price_tier_product(product_id)`。

约束：同一商品区间不重叠；`max_qty` 为空或 `>= min_qty`。

#### 4.2.4 `product_price_history`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `product_id` | BIGINT | 否 | — | 商品 ID |
| `old_price` | DECIMAL(12,2) | 否 | — | 旧基础价 |
| `new_price` | DECIMAL(12,2) | 否 | — | 新基础价 |
| `operator_id` | BIGINT | 否 | — | 操作人 |
| `reason` | VARCHAR(255) | 是 | NULL | 变更原因 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_price_history_product_created(product_id, created_at)`。

### 4.3 客户（3 张）

#### 4.3.1 `customer`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `name` | VARCHAR(128) | 否 | — | 单位名称 |
| `contact_name` | VARCHAR(64) | 否 | — | 联系人 |
| `phone` | VARCHAR(20) | 否 | — | 联系电话 |
| `region` | VARCHAR(64) | 是 | NULL | 地区 |
| `level` | VARCHAR(8) | 否 | `C` | A/B/C |
| `tags` | VARCHAR(255) | 是 | NULL | 标签，逗号分隔 |
| `owner_id` | BIGINT | 否 | — | 归属销售 |
| `remark` | VARCHAR(512) | 是 | NULL | 备注 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | TINYINT | 否 | 0 | 软删除 |

索引：`uk_customer_name_phone(name, phone)`、`idx_customer_owner(owner_id)`、`idx_customer_level(level)`。

#### 4.3.2 `follow_up`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `customer_id` | BIGINT | 否 | — | 客户 ID |
| `user_id` | BIGINT | 否 | — | 跟进人 |
| `type` | VARCHAR(16) | 否 | — | 跟进类型 |
| `content` | VARCHAR(1024) | 否 | — | 跟进内容 |
| `next_time` | DATETIME | 是 | NULL | 下次跟进时间 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_follow_up_customer_created(customer_id, created_at)`、`idx_follow_up_next(next_time)`。

#### 4.3.3 `opportunity`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `customer_id` | BIGINT | 否 | — | 客户 ID |
| `name` | VARCHAR(128) | 否 | — | 商机名称 |
| `stage` | VARCHAR(24) | 否 | `INITIAL` | 商机阶段 |
| `estimated_amount` | DECIMAL(12,2) | 否 | 0.00 | 预计金额 |
| `expected_date` | DATE | 是 | NULL | 预计成交日期 |
| `owner_id` | BIGINT | 否 | — | 归属销售 |
| `remark` | VARCHAR(512) | 是 | NULL | 备注 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | TINYINT | 否 | 0 | 软删除 |

索引：`idx_opportunity_customer_stage(customer_id, stage)`、`idx_opportunity_owner_stage(owner_id, stage)`。

### 4.4 报价（4 张）

#### 4.4.1 `quotation`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `quote_no` | VARCHAR(32) | 否 | — | 报价单号，唯一 |
| `title` | VARCHAR(64) | 否 | — | 方案名称 |
| `customer_id` | BIGINT | 否 | — | 客户 ID |
| `opportunity_id` | BIGINT | 是 | NULL | 商机 ID |
| `status` | VARCHAR(16) | 否 | `DRAFT` | 报价状态 |
| `discount_rate` | DECIMAL(4,3) | 否 | 1.000 | 整单折扣 |
| `tax_rate` | DECIMAL(4,3) | 否 | 0.000 | 税率 |
| `total_amount` | DECIMAL(12,2) | 否 | 0.00 | 未税金额 |
| `final_amount` | DECIMAL(12,2) | 否 | 0.00 | 含税总价 |
| `valid_until` | DATE | 是 | NULL | 有效期 |
| `current_version` | INT | 否 | 1 | 当前版本号 |
| `owner_id` | BIGINT | 否 | — | 归属销售 |
| `submitted_at` | DATETIME | 是 | NULL | 提交审批时间 |
| `approved_at` | DATETIME | 是 | NULL | 审批通过时间 |
| `locked_at` | DATETIME | 是 | NULL | 价格锁定时间 |
| `remark` | VARCHAR(512) | 是 | NULL | 备注 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | TINYINT | 否 | 0 | 软删除 |

索引：`uk_quotation_quote_no(quote_no)`、`idx_quotation_customer(customer_id)`、`idx_quotation_status(status)`、`idx_quotation_owner(owner_id)`、`idx_quotation_created(created_at)`。

#### 4.4.2 `quotation_item`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `quotation_id` | BIGINT | 否 | — | 报价 ID |
| `product_id` | BIGINT | 否 | — | 商品 ID |
| `product_name` | VARCHAR(128) | 否 | — | 名称快照 |
| `unit` | VARCHAR(16) | 否 | — | 单位快照 |
| `qty` | INT | 否 | — | 数量 |
| `list_price` | DECIMAL(12,2) | 否 | — | 阶梯价 |
| `discount_rate` | DECIMAL(4,3) | 否 | 1.000 | 行折扣 |
| `unit_price` | DECIMAL(12,2) | 否 | — | 折后单价 |
| `subtotal` | DECIMAL(12,2) | 否 | — | 行小计 |
| `sort` | INT | 否 | 0 | 排序 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`idx_quotation_item_quotation(quotation_id)`、`idx_quotation_item_product(product_id)`。

#### 4.4.3 `quotation_version`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `quotation_id` | BIGINT | 否 | — | 报价 ID |
| `version_no` | INT | 否 | — | 版本号 |
| `version_type` | VARCHAR(16) | 否 | `MANUAL` | 版本类型 |
| `snapshot` | JSON | 否 | — | 完整快照 |
| `change_summary` | VARCHAR(512) | 是 | NULL | 变更摘要 |
| `created_by` | BIGINT | 否 | — | 创建人 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`uk_quotation_version(quotation_id, version_no)`。

#### 4.4.4 `quotation_share`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `quotation_id` | BIGINT | 否 | — | 报价 ID |
| `token` | VARCHAR(64) | 否 | — | 随机 Token，唯一 |
| `expires_at` | DATETIME | 否 | — | 过期时间 |
| `max_visits` | INT | 否 | 50 | 最大访问次数 |
| `visit_count` | INT | 否 | 0 | 已访问次数 |
| `status` | TINYINT | 否 | 1 | 0 失效 / 1 有效 |
| `created_by` | BIGINT | 否 | — | 创建人 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`uk_quotation_share_token(token)`、`idx_quotation_share_quotation(quotation_id)`。

### 4.5 审批（3 张）

#### 4.5.1 `discount_policy`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `role_code` | VARCHAR(16) | 否 | — | 角色码，唯一 |
| `self_approve_rate` | DECIMAL(4,3) | 否 | 0.950 | 自主折扣下限 |
| `first_approver_role` | VARCHAR(16) | 否 | `MANAGER` | 一级审批角色 |
| `second_threshold_rate` | DECIMAL(4,3) | 否 | 0.800 | 二级审批触发下限 |
| `second_approver_role` | VARCHAR(16) | 否 | `ADMIN` | 二级审批角色 |
| `status` | TINYINT | 否 | 1 | 0 禁用 / 1 启用 |
| `updated_by` | BIGINT | 是 | NULL | 最后修改人 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`uk_discount_policy_role(role_code)`。

#### 4.5.2 `approval_flow`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `biz_type` | VARCHAR(32) | 否 | `QUOTATION` | 业务类型 |
| `biz_id` | BIGINT | 否 | — | 业务 ID |
| `applicant_id` | BIGINT | 否 | — | 申请人 |
| `status` | VARCHAR(16) | 否 | `PENDING` | 审批流状态 |
| `current_step` | INT | 否 | 1 | 当前步骤 |
| `total_steps` | INT | 否 | 1 | 总步骤 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`idx_approval_flow_biz(biz_type, biz_id)`、`idx_approval_flow_status(status)`。

#### 4.5.3 `approval_task`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `flow_id` | BIGINT | 否 | — | 审批流 ID |
| `step_no` | INT | 否 | — | 第几级 |
| `approver_role` | VARCHAR(16) | 否 | — | 审批角色 |
| `approver_id` | BIGINT | 否 | — | 审批人 |
| `action` | VARCHAR(16) | 否 | `PENDING` | 审批动作 |
| `comment` | VARCHAR(512) | 是 | NULL | 意见 |
| `deadline` | DATETIME | 是 | NULL | 截止时间 |
| `acted_at` | DATETIME | 是 | NULL | 处理时间 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_approval_task_flow(flow_id)`、`idx_approval_task_approver(approver_id, action)`。

### 4.6 订单（2 张）

#### 4.6.1 `biz_order`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `order_no` | VARCHAR(32) | 否 | — | 订单号，唯一 |
| `quotation_id` | BIGINT | 否 | — | 报价 ID |
| `quotation_version_id` | BIGINT | 否 | — | 转单时版本 ID |
| `customer_id` | BIGINT | 否 | — | 客户 ID |
| `total_amount` | DECIMAL(12,2) | 否 | — | 订单金额 |
| `status` | VARCHAR(16) | 否 | `PENDING` | 订单状态 |
| `remark` | VARCHAR(512) | 是 | NULL | 备注 |
| `created_by` | BIGINT | 否 | — | 创建人 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | TINYINT | 否 | 0 | 软删除 |

索引：`uk_biz_order_no(order_no)`、`idx_biz_order_customer(customer_id)`、`idx_biz_order_status(status)`、`idx_biz_order_quotation(quotation_id)`。

#### 4.6.2 `biz_order_item`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `order_id` | BIGINT | 否 | — | 订单 ID |
| `product_id` | BIGINT | 否 | — | 商品 ID |
| `product_name` | VARCHAR(128) | 否 | — | 名称快照 |
| `unit` | VARCHAR(16) | 否 | — | 单位 |
| `qty` | INT | 否 | — | 数量 |
| `unit_price` | DECIMAL(12,2) | 否 | — | 成交单价 |
| `subtotal` | DECIMAL(12,2) | 否 | — | 小计 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_biz_order_item_order(order_id)`、`idx_biz_order_item_product(product_id)`。

### 4.7 通知（1 张）

#### 4.7.1 `notification`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `user_id` | BIGINT | 否 | — | 接收人 |
| `title` | VARCHAR(128) | 否 | — | 标题 |
| `content` | VARCHAR(512) | 否 | — | 内容 |
| `type` | VARCHAR(24) | 否 | — | 通知类型 |
| `biz_type` | VARCHAR(32) | 是 | NULL | 业务类型 |
| `biz_id` | BIGINT | 是 | NULL | 业务 ID |
| `read_flag` | TINYINT | 否 | 0 | 0 未读 / 1 已读 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_notification_user_read(user_id, read_flag)`、`idx_notification_created(created_at)`。

### 4.8 AI（7 张）

#### 4.8.1 `ai_conversation`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `user_id` | BIGINT | 否 | — | 用户 |
| `customer_id` | BIGINT | 是 | NULL | 关联客户 |
| `title` | VARCHAR(128) | 否 | — | 会话标题（首条消息摘要） |
| `status` | VARCHAR(16) | 否 | `ACTIVE` | `ACTIVE` / `ARCHIVED` |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`idx_ai_conversation_user_created(user_id, created_at)`。

#### 4.8.2 `ai_message`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `conversation_id` | BIGINT | 否 | — | 会话 ID |
| `role` | VARCHAR(16) | 否 | — | user/assistant/system |
| `content` | TEXT | 否 | — | 内容 |
| `stage` | VARCHAR(24) | 是 | NULL | 阶段 |
| `evidence` | JSON | 是 | NULL | 召回商品、分数、rerank 结果 |
| `tokens` | INT | 是 | NULL | Token 数 |
| `feedback` | TINYINT | 是 | NULL | 1 赞 / -1 踩 |
| `feedback_reason` | VARCHAR(255) | 是 | NULL | 点踩原因 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_ai_message_conversation(conversation_id)`、`idx_ai_message_feedback(feedback)`。

#### 4.8.3 `ai_kb_doc`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `title` | VARCHAR(128) | 否 | — | 文档标题 |
| `source_type` | VARCHAR(16) | 否 | — | PRODUCT/MANUAL/FAQ/QUOTE |
| `source_id` | BIGINT | 是 | NULL | 商品/报价 ID |
| `file_url` | VARCHAR(512) | 是 | NULL | 原文件 URL |
| `status` | VARCHAR(16) | 否 | `PENDING` | 索引状态 |
| `chunk_count` | INT | 否 | 0 | 分块数 |
| `error_msg` | VARCHAR(512) | 是 | NULL | 失败原因 |
| `created_by` | BIGINT | 否 | — | 创建人 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`idx_ai_kb_doc_status(status)`、`idx_ai_kb_doc_source(source_type, source_id)`。

#### 4.8.4 `ai_kb_chunk`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `doc_id` | BIGINT | 否 | — | 文档 ID |
| `chunk_no` | INT | 否 | — | 块序号 |
| `content` | TEXT | 否 | — | 文本内容 |
| `product_id` | BIGINT | 是 | NULL | 关联商品 |
| `qdrant_point_id` | VARCHAR(64) | 是 | NULL | Qdrant 点 ID |
| `token_count` | INT | 是 | NULL | Token 数 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`uk_ai_kb_chunk(doc_id, chunk_no)`、`idx_ai_kb_chunk_product(product_id)`、`idx_ai_kb_chunk_qdrant(qdrant_point_id)`。

#### 4.8.5 `ai_eval_case`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `query` | VARCHAR(512) | 否 | — | 用户问题 |
| `expected_product_ids` | JSON | 否 | — | 期望商品 ID 数组 |
| `category` | VARCHAR(24) | 否 | — | 评测类别 |
| `difficulty` | VARCHAR(8) | 否 | `MEDIUM` | EASY/MEDIUM/HARD |
| `status` | TINYINT | 否 | 1 | 0 禁用 / 1 启用 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |

索引：`idx_ai_eval_case_category(category)`。

#### 4.8.6 `ai_eval_run`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `case_id` | BIGINT | 否 | — | 用例 ID |
| `top5` | JSON | 否 | — | Top5 结果 |
| `recall_at5` | DECIMAL(4,3) | 否 | 0.000 | Recall@5 |
| `mrr` | DECIMAL(4,3) | 否 | 0.000 | MRR |
| `latency_ms` | INT | 否 | 0 | 耗时 |
| `model` | VARCHAR(64) | 是 | NULL | 模型标识 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 运行时间 |

索引：`idx_ai_eval_run_case(case_id)`、`idx_ai_eval_run_created(created_at)`。

#### 4.8.7 `ai_bad_case`

| 字段 | 类型 | 空 | 默认 | 约束/说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT | 否 | AUTO_INCREMENT | 主键 |
| `message_id` | BIGINT | 否 | — | AI 消息 ID |
| `conversation_id` | BIGINT | 否 | — | 会话 ID |
| `reason` | VARCHAR(255) | 否 | — | 原因 |
| `status` | VARCHAR(16) | 否 | `OPEN` | OPEN/PROCESSING/RESOLVED/IGNORED |
| `handler_id` | BIGINT | 是 | NULL | 处理人 |
| `resolution` | VARCHAR(512) | 是 | NULL | 处理结果 |
| `created_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 创建时间 |
| `updated_at` | DATETIME | 否 | CURRENT_TIMESTAMP | 更新时间 |

索引：`idx_ai_bad_case_status(status)`、`idx_ai_bad_case_message(message_id)`。

---

## 5. 表清单汇总

| 分组 | 表 | 说明 |
| --- | --- | --- |
| 系统 | `sys_user` | 用户 |
| 系统 | `sys_role` | 角色 |
| 系统 | `sys_permission` | 权限码 |
| 系统 | `sys_role_permission` | 角色-权限 |
| 系统 | `sys_dict` | 字典 |
| 系统 | `sys_operation_log` | 操作日志 |
| 商品 | `product_category` | 商品分类 |
| 商品 | `product` | 商品/SKU |
| 商品 | `product_price_tier` | 阶梯价 |
| 商品 | `product_price_history` | 价格变更历史 |
| 客户 | `customer` | 客户档案 |
| 客户 | `follow_up` | 跟进记录 |
| 客户 | `opportunity` | 商机 |
| 报价 | `quotation` | 报价单 |
| 报价 | `quotation_item` | 报价明细 |
| 报价 | `quotation_version` | 版本快照 |
| 报价 | `quotation_share` | 分享链接 |
| 审批 | `discount_policy` | 折扣策略 |
| 审批 | `approval_flow` | 审批流实例 |
| 审批 | `approval_task` | 审批任务节点 |
| 订单 | `biz_order` | 订单 |
| 订单 | `biz_order_item` | 订单明细 |
| 通知 | `notification` | 站内通知 |
| AI | `ai_conversation` | 会话 |
| AI | `ai_message` | 消息与检索证据 |
| AI | `ai_kb_doc` | 知识文档 |
| AI | `ai_kb_chunk` | 知识分块 |
| AI | `ai_eval_case` | 评测用例 |
| AI | `ai_eval_run` | 评测结果 |
| AI | `ai_bad_case` | bad case |

**合计 30 张。**

---

## 6. 关键业务约束与事务

### 6.1 算价

```text
阶梯价 = 满足 min_qty <= qty <= max_qty 的 price；无匹配取 base_price
行小计 subtotal = round(list_price × qty × item.discount_rate, 2)
未税金额 total_amount = round(Σsubtotal × quotation.discount_rate, 2)
含税总价 final_amount = round(total_amount × (1 + tax_rate), 2)
```

- 舍入规则：HALF_UP，2 位小数。
- 所有金额使用 `BigDecimal`；禁止 `double`。
- 前端预览使用整数分；最终以 Java 结果为准。

### 6.2 折扣审批

1. 读取 `discount_policy` 中申请人角色的启用策略。
2. `discount_rate >= self_approve_rate`：无需审批。
3. `discount_rate < self_approve_rate`：生成一级审批（`first_approver_role`）。
4. `discount_rate < second_threshold_rate`：追加二级审批（`second_approver_role`）。
5. 审批人等于申请人时跳过该节点；若跳过导致无审批人，交给 `ADMIN`。
6. 审批通过：更新报价状态、`locked_at`、生成 `APPROVE` 快照；同一事务内完成。
7. 审批驳回：报价回 `REJECTED`，不生成通过快照；记录审批意见。
8. 超时：`approval_task.action = TIMEOUT`，`approval_flow.status = TIMEOUT`，报价 `TIMEOUT`。

### 6.3 版本快照

- 触发：手动、提交审批、审批通过、转订单。
- `version_no = quotation.current_version + 1`，同一事务内更新 `current_version`。
- `snapshot` 至少包含：

```json
{
  "quotationId": 1,
  "quoteNo": "Q202612040001",
  "title": "某支队体能考核方案",
  "customer": {"id": 1, "name": "某支队", "contactName": "张三", "phone": "138****0000"},
  "items": [
    {"productId": 2, "productName": "体技能考核管理系统", "unit": "套", "qty": 1,
     "listPrice": 148500.00, "discountRate": 0.950, "unitPrice": 141075.00, "subtotal": 141075.00}
  ],
  "discountRate": 0.950,
  "taxRate": 0.130,
  "totalAmount": 141075.00,
  "finalAmount": 159414.75,
  "validUntil": "2026-12-31",
  "createdAt": "2026-12-04 16:00:00"
}
```

- 快照不可更新、不可删除；回滚以快照为基础新建草稿，并生成新版本。

### 6.4 订单转换

- 前置条件：`quotation.status = APPROVED`。
- 同一事务：
  1. 读取当前版本快照；
  2. 写入 `biz_order` 与 `biz_order_item`；
  3. 更新报价 `status = CONVERTED`；
  4. 写入通知。
- 同一报价存在未取消订单时，拒绝再次转单（`40902`）。
- 订单金额取自快照，不重新读商品价格。

### 6.5 分享链接

- Token：32 位随机字符串（`SecureRandom` + Base64URL）。
- 默认 72 小时、50 次；每次访问 `visit_count + 1`。
- 访问校验顺序：存在 → `status=1` → 未过期 → `visit_count < max_visits`。
- 分享视图不返回 `cost_price`、利润、内部备注、归属销售手机号。

### 6.6 缓存 Key

| Key | 内容 | TTL |
| --- | --- | --- |
| `auth:token:blacklist:{jti}` | 登出 Token | 与 Token 剩余时间一致 |
| `auth:captcha:{key}` | 验证码 | 60s |
| `rate:{scene}:{userId}` | 限流计数 | 60s |
| `product:detail:{id}` | 商品详情 | 5min |
| `product:category:tree` | 分类树 | 10min |
| `sys:dict:{type}` | 字典 | 30min |
| `dashboard:overview:{range}` | 大屏核心指标 | 5min |
| `dashboard:trend:{months}` | 趋势 | 5min |
| `dashboard:my-summary:{userId}` | 个人看板 | 5min |
| `dashboard:category:{range}` | 品类热力 | 5min |
| `dashboard:ranking:{limit}` | 销售排行 | 5min |

### 6.7 数据保留

| 数据 | 保留策略 |
| --- | --- |
| 操作日志 | 90 天，之后归档/清理 |
| 通知 | 180 天 |
| AI 会话与消息 | 180 天，支持管理员清理 |
| 评测运行记录 | 永久保留（数据量小） |
| 报价/订单 | 永久保留（软删除） |

### 6.8 编号规则

| 编号 | 规则 | 示例 |
| --- | --- | --- |
| 报价单号 `quote_no` | `Q` + `yyyyMMdd` + 6 位当日序列 | `Q20261204000001` |
| 订单号 `order_no` | `O` + `yyyyMMdd` + 6 位当日序列 | `O20261204000001` |

- 序列由 Redis `INCR` 生成，Key：`seq:quote:{yyyyMMdd}`、`seq:order:{yyyyMMdd}`，TTL 48 小时。
- 生成后仍依赖数据库唯一索引兜底，冲突时重试 3 次。

### 6.9 MQ 事件契约

| 事件 | Exchange / Routing Key | 生产者 | 消费者 | 载荷 |
| --- | --- | --- | --- | --- |
| 商品索引 | `smartquote.topic` / `product.index` | Java 商品服务 | Python AI | `{productId, eventType, occurredAt}` |
| 审批提醒 | `smartquote.delay` / `approval.remind` | Java 审批服务 | Java 审批服务 | `{taskId, flowId, deadline}` |
| 审批超时 | `smartquote.delay` / `approval.timeout` | Java 审批服务 | Java 审批服务 | `{taskId, flowId, deadline}` |

规则：

- 消息持久化；消费失败重试 3 次后进入死信队列。
- 延迟队列使用 `rabbitmq_delayed_message_exchange` 插件；镜像启动后执行 `rabbitmq-plugins enable rabbitmq_delayed_message_exchange`。
- 消费者必须幂等：按 `taskId` / `productId` 做条件更新或重复 upsert。
- 延迟时间从环境变量读取，测试环境可设为分钟级。

---

## 7. API 通用约定

- 业务前缀：`/api/v1`；AI 前缀：`/ai-api/v1`。
- 认证：`Authorization: Bearer <token>`；分享接口公开。
- 响应：`{code, msg, data, traceId}`；`code=1` 成功。
- 分页：`page`（默认 1）、`size`（默认 10，最大 100）；响应 `records/total/page/size/pages`。
- 排序：`sort=field,asc|desc`，字段白名单。
- 日期：`yyyy-MM-dd HH:mm:ss`；日期：`yyyy-MM-dd`。
- 金额：number，2 位小数；折扣/税率：number，3 位小数。
- ID：number；若未来改为雪花 ID，统一改为 string，需评审。
- 空值：显式返回 `null`，不返回 `undefined`。
- 错误码：见第 10 章。
- 幂等：状态机 + 条件更新；重复操作返回 `40902`。
- 并发：报价更新携带 `expectedUpdatedAt`，不一致返回 `40902`。
- 文件：上传 `multipart/form-data`；下载返回二进制流。

---

## 8. 核心 DTO

### 8.1 通用

```json
// Result<T>
{"code": 1, "msg": "success", "data": {}, "traceId": "a1b2c3d4"}

// PageResult<T>
{"records": [], "total": 0, "page": 1, "size": 10, "pages": 0}
```

### 8.2 认证

```json
// CaptchaVO
{"captchaKey": "c-8f2a", "imageBase64": "data:image/png;base64,..."}

// LoginReq
{"username": "sales01", "password": "Abc12345", "captcha": "8K2D", "captchaKey": "c-8f2a"}

// LoginVO
{"token": "eyJ...", "expiresIn": 28800,
 "user": {"id": 2, "username": "sales01", "name": "李四", "roleCode": "SALES", "permissions": ["quotation:create"]}}
```

### 8.3 报价

```json
// QuotationSaveReq
{
  "title": "某支队体能考核标准方案",
  "customerId": 1001,
  "opportunityId": 2001,
  "taxRate": 0.13,
  "discountRate": 0.95,
  "validUntil": "2026-12-31",
  "remark": "含安装培训",
  "expectedUpdatedAt": "2026-12-04 16:00:00",
  "items": [
    {"productId": 2, "qty": 1, "discountRate": 1.0},
    {"productId": 4, "qty": 1, "discountRate": 1.0}
  ]
}

// QuotationDetailVO
{
  "id": 1, "quoteNo": "Q202612040001", "title": "某支队体能考核标准方案",
  "status": "DRAFT", "customerId": 1001, "customerName": "某支队",
  "ownerId": 2, "ownerName": "李四",
  "discountRate": 0.95, "taxRate": 0.13,
  "totalAmount": 202950.00, "finalAmount": 229333.50,
  "validUntil": "2026-12-31", "currentVersion": 1,
  "lockedAt": null, "updatedAt": "2026-12-04 16:00:00",
  "items": [
    {"id": 11, "productId": 2, "productName": "体技能考核管理系统", "unit": "套", "qty": 1,
     "listPrice": 148500.00, "discountRate": 1.0, "unitPrice": 148500.00, "subtotal": 148500.00}
  ]
}
```

### 8.4 审批

```json
// ApprovalActionReq
{"comment": "同意，按此价格执行"}

// ApprovalTaskVO
{
  "id": 31, "flowId": 12, "quotationId": 1, "quoteNo": "Q202612040001",
  "customerName": "某支队", "applicantName": "李四",
  "discountRate": 0.95, "finalAmount": 229333.50,
  "action": "PENDING", "deadline": "2026-12-06 16:00:00",
  "createdAt": "2026-12-04 16:00:00"
}
```

### 8.5 AI

```json
// AiChatReq
{"conversationId": null, "customerId": 1001,
 "message": "200 人的支队，预算 50 万，要体能考核和理论考核"}

// PlanItemVO
{"productId": 2, "productName": "体技能考核管理系统", "qty": 1,
 "unitPrice": 148500.00, "subtotal": 148500.00, "reason": "满足现场考核与远程考核"}
```

### 8.6 其他关键 DTO 字段

| DTO | 字段 |
| --- | --- |
| `CategorySaveReq` | `parentId`(number, 0=根)、`name`(string)、`sort`(number)、`status`(0/1) |
| `DictItemVO` | `key`、`label`、`sort` |
| `CategoryVO` | `id`、`parentId`、`name`、`sort`、`status`、`children[]` |
| `ProductSaveReq` | `code`、`categoryId`、`name`、`unit`、`basePrice`、`costPrice`、`params`(object)、`tags`、`description`、`imageUrl`、`minQty`、`maxQty`、`status`、`priceTiers[]` |
| `PriceTierReq` | `minQty`(int)、`maxQty`(int/null)、`price`(number) |
| `ProductVO` | `id`、`code`、`name`、`categoryId`、`categoryName`、`unit`、`basePrice`、`tags`、`imageUrl`、`minQty`、`maxQty`、`status` |
| `ProductDetailVO` | 继承 `ProductVO`，增加 `costPrice`、`params`、`description`、`priceTiers[]`、`version` |
| `PriceHistoryVO` | `oldPrice`、`newPrice`、`operatorName`、`reason`、`createdAt` |
| `FileVO` | `fileId`、`url`、`name`、`size`、`contentType` |
| `ImportResultVO` | `total`、`successCount`、`errors[]`（`rowNum`、`field`、`message`） |
| `CustomerSaveReq` | `name`、`contactName`、`phone`、`region`、`level`、`tags`、`remark`、`ownerId`（仅 ADMIN 可指定，销售默认本人） |
| `CustomerVO` | `id`、`name`、`contactName`、`phone`、`region`、`level`、`tags`、`ownerId`、`ownerName`、`lastFollowAt` |
| `Customer360VO` | `customer`、`quotations[]`、`orders[]`、`followUps[]`、`opportunities[]`、`dealAmount` |
| `FollowUpSaveReq` | `type`、`content`、`nextTime` |
| `OpportunitySaveReq` | `customerId`、`name`、`stage`、`estimatedAmount`、`expectedDate`、`remark` |
| `QuotationItemSaveReq` | `productId`、`qty`、`discountRate`(0.700–1.000) |
| `QuotationListItemVO` | `id`、`quoteNo`、`title`、`customerName`、`status`、`finalAmount`、`ownerName`、`updatedAt` |
| `VersionVO` | `id`、`versionNo`、`versionType`、`changeSummary`、`createdByName`、`createdAt` |
| `VersionDiffVO` | `fromVersion`、`toVersion`、`amountDiff`、`added[]`、`removed[]`、`changed[]` |
| `ShareVO` | `token`、`url`、`expiresAt`、`maxVisits` |
| `SharedQuotationVO` | `quoteNo`、`title`、`companyName`、`companyPhone`、`customerName`、`items[]`、`discountRate`、`finalAmount`、`validUntil` |
| `ApprovalFlowVO` | `flowId`、`status`、`totalSteps`、`currentStep`、`tasks[]` |
| `DiscountPolicySaveReq` | `roleCode`、`selfApproveRate`、`firstApproverRole`、`secondThresholdRate`、`secondApproverRole`、`status` |
| `OrderListItemVO` | `id`、`orderNo`、`customerName`、`quoteNo`、`totalAmount`、`status`、`createdAt` |
| `OrderDetailVO` | 继承 `OrderListItemVO`，增加 `items[]`、`quotationVersionId`、`statusTimeline[]`、`remark` |
| `OrderStatusReq` | `toStatus`、`remark` |
| `MySummaryVO` | `myQuotationCount`、`pendingApprovalCount`、`monthDealAmount`、`recentQuotations[]` |
| `OverviewVO` | `quoteAmount`、`dealAmount`、`conversionRate`、`avgCustomerValue`、`avgApprovalHours`、`aiAdoptionRate` |
| `TrendVO` | `months[]`、`quoteAmounts[]`、`dealAmounts[]` |
| `CategoryHeatVO` | `categoryId`、`categoryName`、`amount`、`ratio` |
| `RankingVO` | `ownerId`、`ownerName`、`dealAmount`、`orderCount` |
| `ConversationVO` | `id`、`title`、`status`、`updatedAt` |
| `ConversationDetailVO` | `conversation`、`messages[]`（含 `evidence`） |
| `KbDocVO` | `id`、`title`、`sourceType`、`status`、`chunkCount`、`errorMsg`、`updatedAt` |
| `TaskVO` | `taskId`、`status`、`message` |
| `EvalReportVO` | `caseCount`、`recallAt5`、`mrr`、`avgLatencyMs`、`runs[]` |
| `BadCaseVO` | `id`、`messageId`、`reason`、`status`、`handlerName`、`resolution`、`createdAt` |

---

## 9. 接口清单（87 个）

> 下表省略 `/api/v1` 前缀；AI 组前缀为 `/ai-api/v1`。`阶段`列：`MVP` 必做，`P2` 二期。

### 9.1 认证与系统（11）

| 阶段 | 方法 | 路径 | 入参 | 出参 | 主要错误 |
| --- | --- | --- | --- | --- | --- |
| MVP | GET | `/auth/captcha` | — | `CaptchaVO` | 50001 |
| MVP | POST | `/auth/login` | `LoginReq` | `LoginVO` | 40001/40101/42901 |
| MVP | POST | `/auth/logout` | Header Token | `null` | 40101 |
| MVP | GET | `/auth/me` | — | `UserVO` | 40101 |
| MVP | GET | `/dicts` | `types`（逗号分隔） | `Map<string, DictItemVO[]>` | 40101 |
| MVP | GET | `/users` | `keyword,roleCode,status,page,size` | `Page<UserVO>` | 40301 |
| MVP | POST | `/users` | `UserSaveReq` | `id` | 40901 |
| MVP | PUT | `/users/{id}` | `UserSaveReq` | `null` | 40401/40901 |
| MVP | PUT | `/users/{id}/password` | `{password}` | `null` | 40401 |
| MVP | GET | `/roles` | — | `RoleVO[]`（含权限码） | 40301 |
| MVP | GET | `/logs` | `module,userId,start,end,page,size` | `Page<LogVO>` | 40301 |

### 9.2 商品与文件（14）

| 阶段 | 方法 | 路径 | 入参 | 出参 | 主要错误 |
| --- | --- | --- | --- | --- | --- |
| MVP | GET | `/categories` | — | `CategoryVO[]` | 50001 |
| MVP | POST | `/categories` | `CategorySaveReq` | `id` | 40901 |
| MVP | PUT | `/categories/{id}` | `CategorySaveReq` | `null` | 40401/40901 |
| MVP | DELETE | `/categories/{id}` | — | `null` | 40902（分类下有商品） |
| MVP | GET | `/products` | `keyword,categoryId,minPrice,maxPrice,status,page,size` | `Page<ProductVO>` | 40001 |
| MVP | GET | `/products/{id}` | — | `ProductDetailVO` | 40401 |
| MVP | GET | `/products/{id}/price-history` | — | `PriceHistoryVO[]` | 40401 |
| MVP | POST | `/products` | `ProductSaveReq` | `id` | 40901 |
| MVP | PUT | `/products/{id}` | `ProductSaveReq` | `null` | 40401/40901 |
| MVP | DELETE | `/products/{id}` | — | `null` | 40401 |
| MVP | PUT | `/products/{id}/status` | `{status}` | `null` | 40401 |
| MVP | POST | `/products/import` | `file`（xlsx/xls） | `ImportResultVO` | 41301/41501 |
| MVP | GET | `/products/export-template` | — | xlsx 文件 | 50001 |
| MVP | POST | `/files/upload` | `file,bizType` | `FileVO` | 41301/41501 |

`DELETE /products/{id}` 使用 `product:delete` 权限并执行逻辑删除；历史报价仍通过既有快照查看，不受商品删除或下架影响。新报价通过 `GET /products?status=1` 获取可选商品，仅返回上架商品。

### 9.3 客户与商机（11）

| 阶段 | 方法 | 路径 | 入参 | 出参 | 主要错误 |
| --- | --- | --- | --- | --- | --- |
| MVP | GET | `/customers` | `keyword,level,ownerId,page,size` | `Page<CustomerVO>` | 40301 |
| MVP | POST | `/customers` | `CustomerSaveReq` | `id` | 40901 |
| MVP | PUT | `/customers/{id}` | `CustomerSaveReq` | `null` | 40401/40901 |
| MVP | DELETE | `/customers/{id}` | — | `null` | 40401/40301 |
| MVP | GET | `/customers/{id}/360` | — | `Customer360VO` | 40401/40301 |
| MVP | GET | `/customers/{id}/follow-ups` | `page,size` | `Page<FollowUpVO>` | 40401 |
| MVP | POST | `/customers/{id}/follow-ups` | `FollowUpSaveReq` | `id` | 40401 |
| MVP | GET | `/opportunities` | `customerId,stage,ownerId,page,size` | `Page<OpportunityVO>` | 40301 |
| MVP | POST | `/opportunities` | `OpportunitySaveReq` | `id` | 40901 |
| MVP | PUT | `/opportunities/{id}` | `OpportunitySaveReq` | `null` | 40401 |
| MVP | PUT | `/opportunities/{id}/stage` | `{stage}` | `null` | 40902 |

### 9.4 报价（21）

| 阶段 | 方法 | 路径 | 入参 | 出参 | 主要错误 |
| --- | --- | --- | --- | --- | --- |
| MVP | GET | `/quotations` | `status,customerId,keyword,start,end,page,size` | `Page<QuotationListItemVO>` | 40301 |
| MVP | POST | `/quotations` | `QuotationSaveReq` | `QuotationDetailVO` | 40001/40902 |
| MVP | GET | `/quotations/{id}` | — | `QuotationDetailVO` | 40401/40301 |
| MVP | POST | `/quotations/{id}/copy` | — | `QuotationDetailVO` | 40902 |
| MVP | PUT | `/quotations/{id}` | `QuotationSaveReq` | `QuotationDetailVO` | 40902 |
| MVP | DELETE | `/quotations/{id}` | — | `null` | 40902 |
| MVP | POST | `/quotations/{id}/items` | `QuotationItemSaveReq` | `QuotationItemVO` | 40902 |
| MVP | PUT | `/quotations/{id}/items/{itemId}` | `QuotationItemSaveReq` | `QuotationItemVO` | 40902 |
| MVP | DELETE | `/quotations/{id}/items/{itemId}` | — | `null` | 40902 |
| MVP | POST | `/quotations/{id}/recalculate` | — | `QuotationDetailVO` | 40902 |
| MVP | POST | `/quotations/{id}/versions` | `{changeSummary}` | `VersionVO` | 40902 |
| MVP | GET | `/quotations/{id}/versions` | — | `VersionVO[]` | 40401 |
| MVP | GET | `/quotations/{id}/versions/compare` | `from,to` | `VersionDiffVO` | 40001 |
| MVP | POST | `/quotations/{id}/versions/{no}/rollback` | — | `QuotationDetailVO` | 40902 |
| MVP | POST | `/quotations/{id}/submit-approval` | `{comment?}` | `ApprovalFlowVO` | 40902 |
| MVP | POST | `/quotations/{id}/convert-order` | `{remark?}` | `OrderVO` | 40902 |
| MVP | GET | `/quotations/{id}/export` | `format=excel\|pdf` | 文件流 | 40902 |
| MVP | POST | `/quotations/{id}/share` | `{expiresInHours,maxVisits}` | `ShareVO` | 40902 |
| MVP | GET | `/share/{token}` | — | `SharedQuotationVO` | 40401/40902 |
| MVP | GET | `/share/{token}/export` | — | PDF 文件流 | 40401/40902 |
| MVP | GET | `/quotations/compare` | `ids=1,2,3`（2–4 个） | `QuotationCompareVO` | 40001/40902 |

> 路由顺序：`GET /quotations/compare` 必须注册在 `GET /quotations/{id}` 之前，或使用独立前缀，避免 `{id}` 吞掉 `compare`。

### 9.5 审批与通知（10）

| 阶段 | 方法 | 路径 | 入参 | 出参 | 主要错误 |
| --- | --- | --- | --- | --- | --- |
| MVP | GET | `/approvals/todo` | `page,size` | `Page<ApprovalTaskVO>` | 40301 |
| MVP | GET | `/approvals/done` | `page,size` | `Page<ApprovalTaskVO>` | 40301 |
| MVP | POST | `/approvals/{taskId}/approve` | `{comment?}` | `null` | 40301/40902 |
| MVP | POST | `/approvals/{taskId}/reject` | `{comment}`（≥5 字） | `null` | 40001/40301/40902 |
| MVP | GET | `/approvals/flows/{flowId}` | — | `ApprovalFlowDetailVO` | 40401/40301 |
| MVP | GET | `/discount-policies` | — | `DiscountPolicyVO[]` | 40301 |
| MVP | PUT | `/discount-policies/{id}` | `DiscountPolicySaveReq` | `null` | 40001 |
| MVP | GET | `/notifications` | `readFlag,page,size` | `Page<NotificationVO>`（含 `unreadCount`） | 40101 |
| MVP | PUT | `/notifications/{id}/read` | — | `null` | 40401 |
| MVP | PUT | `/notifications/read-all` | — | `null` | 40101 |

### 9.6 订单（4）

| 阶段 | 方法 | 路径 | 入参 | 出参 | 主要错误 |
| --- | --- | --- | --- | --- | --- |
| MVP | GET | `/orders` | `status,customerId,start,end,page,size` | `Page<OrderListItemVO>` | 40301 |
| MVP | GET | `/orders/{id}` | — | `OrderDetailVO` | 40401/40301 |
| MVP | PUT | `/orders/{id}/status` | `{toStatus,remark?}` | `null` | 40902 |
| MVP | GET | `/orders/{id}/export` | — | xlsx 文件 | 40401 |

### 9.7 大屏（6）

| 阶段 | 方法 | 路径 | 入参 | 出参 | 主要错误 |
| --- | --- | --- | --- | --- | --- |
| MVP | GET | `/dashboard/overview` | `start,end` | `OverviewVO` | 40301 |
| MVP | GET | `/dashboard/my-summary` | — | `MySummaryVO` | 40101 |
| MVP | GET | `/dashboard/trend` | `months=12` | `TrendVO` | 40301 |
| MVP | GET | `/dashboard/category-heat` | `start,end` | `CategoryHeatVO[]` | 40301 |
| MVP | GET | `/dashboard/ranking` | `limit=10` | `RankingVO[]` | 40301 |
| P2 | GET | `/screen/stream` | Header Token | SSE 事件 | 40101/50001 |

指标口径（`start`/`end` 按自然日闭区间，未传时默认最近 30 天；`ranking` 统计全部已完成订单）：

| 指标 | 口径 |
| --- | --- |
| `quoteAmount` | 区间内创建且未删除报价的 `final_amount` 之和 |
| `dealAmount` | 区间内变为 `COMPLETED` 且未删除订单的 `total_amount` 之和（以 `updated_at` 为准） |
| `conversionRate` | 区间内已完成订单数 / 区间内创建报价数，保留 4 位，最大 1 |
| `avgCustomerValue` | `dealAmount` / 区间内已完成订单的去重客户数，保留 2 位 |
| `avgApprovalHours` | 区间内 `APPROVED` 审批流的（`updated_at - created_at`）平均小时数，保留 2 位 |
| `aiAdoptionRate` | 区间内创建、且负责人在同客户（或未绑定客户）下先有 AI 会话的报价数 / 区间内 AI 会话数，保留 4 位，最大 1 |
| `categoryHeat.ratio` | 品类报价明细 `subtotal` 之和 / 全部品类之和 |
| `mySummary.pendingApprovalCount` | 当前用户为审批人、任务与流程均为 `PENDING` 且处于当前步骤的任务数 |
| `mySummary.monthDealAmount` | 当前用户本月完成订单的 `total_amount` 之和 |

> 大屏接口要求 `dashboard:view`；`/dashboard/my-summary` 仅要求登录（40101）。

### 9.8 AI（12）

| 阶段 | 方法 | 路径（前缀 `/ai-api/v1`） | 入参 | 出参 | 主要错误 |
| --- | --- | --- | --- | --- | --- |
| MVP | POST | `/chat` | `AiChatReq` | SSE（stage/delta/plan/error/done） | 50301/50401 |
| MVP | GET | `/conversations` | `page,size` | `Page<ConversationVO>` | 40101 |
| MVP | GET | `/conversations/{id}` | — | `ConversationDetailVO` | 40401/40301 |
| MVP | POST | `/messages/{id}/feedback` | `{feedback,reason?}` | `null` | 40401 |
| MVP | GET | `/kb/docs` | `status,page,size` | `Page<KbDocVO>` | 40301 |
| MVP | POST | `/kb/docs` | `file,title,sourceType` | `KbDocVO` | 41301/41501 |
| P2 | DELETE | `/kb/docs/{id}` | — | `null` | 40401 |
| MVP | POST | `/kb/rebuild` | `{docId?}` | `TaskVO` | 50001 |
| P2 | GET | `/eval/report` | — | `EvalReportVO` | 40301 |
| P2 | GET | `/bad-cases` | `status,page,size` | `Page<BadCaseVO>` | 40301 |
| P2 | PUT | `/bad-cases/{id}` | `{status,resolution}` | `null` | 40401 |
| P2 | POST | `/eval/run` | `{caseIds?}` | `EvalRunVO` | 50001 |

**合计：11 + 14 + 11 + 21 + 10 + 4 + 6 + 12 = 89 个接口。**

客户数据范围：`SALES` 与 `CUSTOMER` 仅能访问本人归属客户（列表自动按本人过滤，详情/360/编辑/删除他人客户返回 40301）；`MANAGER`、`ADMIN`、`VIEWER` 可访问全部客户，`VIEWER` 只读。客户删除为逻辑删除，历史报价与订单保留；单位+电话唯一性含已删除记录。

> 与 `reference_files/docs/开发文档.md` 的 65 个估算相比，本文件补齐了商机 CRUD、商品文件上传、多方案对比、折扣策略、通知全部已读、知识库管理、bad case 与评测等管理接口。以后者为准。

---

## 10. 错误码

| HTTP | code | 含义 | 典型场景 |
| --- | --- | --- | --- |
| 200 | 1 | 成功 | — |
| 400 | 40001 | 参数校验失败 | 必填缺失、格式错误、区间非法 |
| 401 | 40101 | 未登录/Token 失效 | 无 Token、过期、黑名单 |
| 403 | 40301 | 无权限 | 跨用户访问、非审批人 |
| 404 | 40401 | 资源不存在 | 报价/客户/文档不存在 |
| 409 | 40901 | 唯一性冲突 | 用户名、商品编码、客户重复 |
| 409 | 40902 | 状态/并发冲突 | 非草稿编辑、重复审批、重复转单、版本过期 |
| 413 | 41301 | 文件过大 | 图片 > 5MB、文档 > 20MB |
| 415 | 41501 | 文件类型不支持 | 非允许扩展名 |
| 429 | 42901 | 请求过频 | 登录、AI 对话、导出 |
| 500 | 50001 | 服务异常 | 未捕获异常 |
| 503 | 50301 | AI 服务不可用 | 云端不可达、服务未启动 |
| 504 | 50401 | AI 超时 | 云端 60 秒超时 |

---

## 11. 数据初始化与迁移

### 11.1 种子数据

1. 五个角色：`CUSTOMER`、`SALES`、`MANAGER`、`ADMIN`、`VIEWER`。
2. 权限码：按模块初始化，至少覆盖 `quotation:*`、`approval:*`、`product:*`、`customer:*`、`order:*`、`dashboard:*`、`system:*`、`ai:*`。
3. 初始账号仅两个：
   - `admin`（`ADMIN`）：全部权限，用于数据维护；
   - `demo`（`VIEWER`）：只读展示账号，仅分配查看类权限码（`*:view`、`dashboard:personal`、`ai:chat`、`ai:conversation`、`system:dict`），所有写接口返回 403。
4. `VIEWER` 的只读约束由后端权限校验强制执行，前端隐藏按钮仅作交互提示。`ai:chat` 允许使用但需按 IP 限流，仅允许写入 AI 会话相关表。
5. 同一账号支持多端并发登录：JWT 无状态，登出黑名单按 `jti` 失效，禁止按用户踢下线；登录限流按 IP 统计。
6. 商品分类：软件系统、智能考训设备、配套服务。
7. 折扣策略：`SALES` 自主 0.950、二级 0.800；`MANAGER` 自主 0.850、二级 0.700。
8. 字典：商品单位、客户等级、商机阶段、跟进类型。

### 11.2 原项目迁移

| 原表 | 新表 | 映射 |
| --- | --- | --- |
| `user` | `sys_user` | `username/password/name/state`；`state` 0/1 映射角色或状态，需人工确认 |
| `orders` | `biz_order` | 生成 `order_no`，`quotation_id` 为空的历史单需补建报价或标记迁移单 |
| `order_items` | `biz_order_item` | 保留商品名称与价格快照 |

迁移脚本要求：

- 只读原库，不修改原库；
- 先 dry-run 输出统计与异常行；
- 金额按分校验，差异行人工复核；
- 迁移完成后对账：订单数、总金额、商品数。

---

## 12. 变更记录

| 版本 | 日期 | 变更 |
| --- | --- | --- |
| v1.0 | 2026-12-04 | 首版定稿候选：30 张表、枚举、关系、事务、87 个接口、DTO、错误码、迁移方案 |
| v1.1 | 2026-12-05 | 新增 `VIEWER` 只读角色；初始账号收敛为 `admin` 与 `demo`；补充只读约束、并发登录与限流说明 |
| v1.2 | 2026-12-06 | T20 评审确认新增 `DELETE /products/{id}` 商品逻辑删除接口；明确新报价使用 `status=1` 筛选上架商品；接口总数调整为 88 |
| v1.3 | 2026-12-06 | T24 评审确认新增 `DELETE /customers/{id}` 客户逻辑删除接口；补充客户数据范围与去重规则；接口总数调整为 89 |
| v1.4 | 2026-12-07 | T43 补充大屏聚合口径与 Redis 缓存键；AI 知识库、bad case 与评测接口对齐实现 |
| v1.5 | 2026-12-07 | T73 最终一致性复核：确认 30 张表、89 个接口及 AI 路由均已回写，无新增表或接口契约变更 |
