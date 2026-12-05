-- 智选报价云数据库初始化脚本
-- 版本：v1.0
-- 日期：2026-12-05
-- 说明：创建数据库及 30 张业务表
-- 字符集：utf8mb4 / utf8mb4_0900_ai_ci

-- ============================================================
-- 1. 创建数据库
-- ============================================================
CREATE DATABASE IF NOT EXISTS `smartquote`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE `smartquote`;

-- ============================================================
-- 2. 系统模块（6 张表）
-- ============================================================

-- 2.1 用户表
CREATE TABLE IF NOT EXISTS `sys_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` VARCHAR(64) NOT NULL COMMENT '账号，唯一',
  `password` VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希',
  `name` VARCHAR(64) NOT NULL COMMENT '姓名',
  `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
  `role_code` VARCHAR(16) NOT NULL DEFAULT 'CUSTOMER' COMMENT '角色码：CUSTOMER/SALES/MANAGER/ADMIN',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0 禁用 / 1 启用',
  `last_login_at` DATETIME DEFAULT NULL COMMENT '最后登录时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '软删除：0 正常 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_username` (`username`),
  KEY `idx_sys_user_role_status` (`role_code`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';

-- 2.2 角色表
CREATE TABLE IF NOT EXISTS `sys_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` VARCHAR(16) NOT NULL COMMENT '角色码，唯一',
  `name` VARCHAR(32) NOT NULL COMMENT '角色名称',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '描述',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0 禁用 / 1 启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_role_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色表';

-- 2.3 权限表
CREATE TABLE IF NOT EXISTS `sys_permission` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` VARCHAR(64) NOT NULL COMMENT '权限码，如 quotation:create，唯一',
  `name` VARCHAR(64) NOT NULL COMMENT '权限名称',
  `type` VARCHAR(16) NOT NULL DEFAULT 'API' COMMENT '类型：MENU/BUTTON/API',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父级 ID，0 为根',
  `path` VARCHAR(128) DEFAULT NULL COMMENT '前端路由或资源路径',
  `sort` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_permission_code` (`code`),
  KEY `idx_sys_permission_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限表';

-- 2.4 角色权限关联表
CREATE TABLE IF NOT EXISTS `sys_role_permission` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_code` VARCHAR(16) NOT NULL COMMENT '角色码',
  `permission_id` BIGINT NOT NULL COMMENT '权限 ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_role_permission` (`role_code`, `permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色权限关联表';

-- 2.5 字典表
CREATE TABLE IF NOT EXISTS `sys_dict` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `dict_type` VARCHAR(64) NOT NULL COMMENT '字典类型，如 product_unit',
  `dict_key` VARCHAR(64) NOT NULL COMMENT '字典键',
  `dict_label` VARCHAR(128) NOT NULL COMMENT '展示文案',
  `sort` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0 禁用 / 1 启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_dict_type_key` (`dict_type`, `dict_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典表';

-- 2.6 操作日志表
CREATE TABLE IF NOT EXISTS `sys_operation_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT DEFAULT NULL COMMENT '操作用户',
  `username` VARCHAR(64) DEFAULT NULL COMMENT '账号快照',
  `module` VARCHAR(64) NOT NULL COMMENT '模块',
  `action` VARCHAR(64) NOT NULL COMMENT '动作',
  `method` VARCHAR(8) NOT NULL COMMENT 'HTTP 方法',
  `path` VARCHAR(255) NOT NULL COMMENT '请求路径',
  `params` TEXT COMMENT '参数摘要（脱敏、截断 2000 字）',
  `ip` VARCHAR(64) DEFAULT NULL COMMENT '客户端 IP',
  `cost_ms` INT NOT NULL DEFAULT 0 COMMENT '耗时（毫秒）',
  `result_code` INT NOT NULL DEFAULT 1 COMMENT '业务码',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_sys_log_user_created` (`user_id`, `created_at`),
  KEY `idx_sys_log_module_created` (`module`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志表';

-- ============================================================
-- 3. 商品模块（4 张表）
-- ============================================================

-- 3.1 商品分类表
CREATE TABLE IF NOT EXISTS `product_category` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父级，0 为根',
  `name` VARCHAR(64) NOT NULL COMMENT '分类名称',
  `sort` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0 禁用 / 1 启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '软删除：0 正常 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_category_parent_name` (`parent_id`, `name`),
  KEY `idx_product_category_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品分类表';

-- 3.2 商品表
CREATE TABLE IF NOT EXISTS `product` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` VARCHAR(64) NOT NULL COMMENT '商品编码，唯一',
  `category_id` BIGINT NOT NULL COMMENT '分类 ID',
  `name` VARCHAR(128) NOT NULL COMMENT '商品名称',
  `unit` VARCHAR(16) NOT NULL DEFAULT '套' COMMENT '单位',
  `base_price` DECIMAL(12,2) NOT NULL COMMENT '基础价',
  `cost_price` DECIMAL(12,2) DEFAULT NULL COMMENT '成本价，仅管理端可见',
  `params` JSON DEFAULT NULL COMMENT '参数键值对',
  `tags` VARCHAR(255) DEFAULT NULL COMMENT '卖点标签，逗号分隔',
  `description` TEXT COMMENT '描述，供 AI 检索',
  `image_url` VARCHAR(512) DEFAULT NULL COMMENT '主图 URL',
  `min_qty` INT NOT NULL DEFAULT 1 COMMENT '最小购买量',
  `max_qty` INT DEFAULT NULL COMMENT '最大购买量，NULL 不限',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0 下架 / 1 上架',
  `version` INT NOT NULL DEFAULT 1 COMMENT '价格版本号，每次改价 +1',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '软删除：0 正常 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_code` (`code`),
  KEY `idx_product_category_status` (`category_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品表';

-- 3.3 商品阶梯价表
CREATE TABLE IF NOT EXISTS `product_price_tier` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `product_id` BIGINT NOT NULL COMMENT '商品 ID',
  `min_qty` INT NOT NULL COMMENT '区间起始（含）',
  `max_qty` INT DEFAULT NULL COMMENT '区间结束（含），NULL 表示以上',
  `price` DECIMAL(12,2) NOT NULL COMMENT '阶梯单价',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_price_tier_product_min` (`product_id`, `min_qty`),
  KEY `idx_price_tier_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品阶梯价表';

-- 3.4 商品价格历史表
CREATE TABLE IF NOT EXISTS `product_price_history` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `product_id` BIGINT NOT NULL COMMENT '商品 ID',
  `old_price` DECIMAL(12,2) NOT NULL COMMENT '旧基础价',
  `new_price` DECIMAL(12,2) NOT NULL COMMENT '新基础价',
  `operator_id` BIGINT NOT NULL COMMENT '操作人',
  `reason` VARCHAR(255) DEFAULT NULL COMMENT '变更原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_price_history_product_created` (`product_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品价格历史表';

-- ============================================================
-- 4. 客户模块（3 张表）
-- ============================================================

-- 4.1 客户表
CREATE TABLE IF NOT EXISTS `customer` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(128) NOT NULL COMMENT '单位名称',
  `contact_name` VARCHAR(64) NOT NULL COMMENT '联系人',
  `phone` VARCHAR(20) NOT NULL COMMENT '联系电话',
  `region` VARCHAR(64) DEFAULT NULL COMMENT '地区',
  `level` VARCHAR(8) NOT NULL DEFAULT 'C' COMMENT '客户等级：A/B/C',
  `tags` VARCHAR(255) DEFAULT NULL COMMENT '标签，逗号分隔',
  `owner_id` BIGINT NOT NULL COMMENT '归属销售',
  `remark` VARCHAR(512) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '软删除：0 正常 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_customer_name_phone` (`name`, `phone`),
  KEY `idx_customer_owner` (`owner_id`),
  KEY `idx_customer_level` (`level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='客户表';

-- 4.2 跟进记录表
CREATE TABLE IF NOT EXISTS `follow_up` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `customer_id` BIGINT NOT NULL COMMENT '客户 ID',
  `user_id` BIGINT NOT NULL COMMENT '跟进人',
  `type` VARCHAR(16) NOT NULL COMMENT '跟进类型：PHONE/VISIT/WECHAT/EMAIL/OTHER',
  `content` VARCHAR(1024) NOT NULL COMMENT '跟进内容',
  `next_time` DATETIME DEFAULT NULL COMMENT '下次跟进时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_follow_up_customer_created` (`customer_id`, `created_at`),
  KEY `idx_follow_up_next` (`next_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='跟进记录表';

-- 4.3 商机表
CREATE TABLE IF NOT EXISTS `opportunity` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `customer_id` BIGINT NOT NULL COMMENT '客户 ID',
  `name` VARCHAR(128) NOT NULL COMMENT '商机名称',
  `stage` VARCHAR(24) NOT NULL DEFAULT 'INITIAL' COMMENT '商机阶段：INITIAL/NEED_CONFIRMED/QUOTING/WON/LOST',
  `estimated_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '预计金额',
  `expected_date` DATE DEFAULT NULL COMMENT '预计成交日期',
  `owner_id` BIGINT NOT NULL COMMENT '归属销售',
  `remark` VARCHAR(512) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '软删除：0 正常 / 1 已删除',
  PRIMARY KEY (`id`),
  KEY `idx_opportunity_customer_stage` (`customer_id`, `stage`),
  KEY `idx_opportunity_owner_stage` (`owner_id`, `stage`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商机表';

-- ============================================================
-- 5. 报价模块（4 张表）
-- ============================================================

-- 5.1 报价单表
CREATE TABLE IF NOT EXISTS `quotation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `quote_no` VARCHAR(32) NOT NULL COMMENT '报价单号，唯一',
  `title` VARCHAR(64) NOT NULL COMMENT '方案名称',
  `customer_id` BIGINT NOT NULL COMMENT '客户 ID',
  `opportunity_id` BIGINT DEFAULT NULL COMMENT '商机 ID',
  `status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '报价状态：DRAFT/PENDING/APPROVED/REJECTED/TIMEOUT/CONVERTED/EXPIRED',
  `discount_rate` DECIMAL(4,3) NOT NULL DEFAULT 1.000 COMMENT '整单折扣',
  `tax_rate` DECIMAL(4,3) NOT NULL DEFAULT 0.000 COMMENT '税率',
  `total_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '未税金额',
  `final_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '含税总价',
  `valid_until` DATE DEFAULT NULL COMMENT '有效期',
  `current_version` INT NOT NULL DEFAULT 1 COMMENT '当前版本号',
  `owner_id` BIGINT NOT NULL COMMENT '归属销售',
  `submitted_at` DATETIME DEFAULT NULL COMMENT '提交审批时间',
  `approved_at` DATETIME DEFAULT NULL COMMENT '审批通过时间',
  `locked_at` DATETIME DEFAULT NULL COMMENT '价格锁定时间',
  `remark` VARCHAR(512) DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '软删除：0 正常 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quotation_quote_no` (`quote_no`),
  KEY `idx_quotation_customer` (`customer_id`),
  KEY `idx_quotation_status` (`status`),
  KEY `idx_quotation_owner` (`owner_id`),
  KEY `idx_quotation_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报价单表';

-- 5.2 报价明细表
CREATE TABLE IF NOT EXISTS `quotation_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `quotation_id` BIGINT NOT NULL COMMENT '报价 ID',
  `product_id` BIGINT NOT NULL COMMENT '商品 ID',
  `product_name` VARCHAR(128) NOT NULL COMMENT '名称快照',
  `unit` VARCHAR(16) NOT NULL COMMENT '单位快照',
  `qty` INT NOT NULL COMMENT '数量',
  `list_price` DECIMAL(12,2) NOT NULL COMMENT '阶梯价',
  `discount_rate` DECIMAL(4,3) NOT NULL DEFAULT 1.000 COMMENT '行折扣',
  `unit_price` DECIMAL(12,2) NOT NULL COMMENT '折后单价',
  `subtotal` DECIMAL(12,2) NOT NULL COMMENT '行小计',
  `sort` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_quotation_item_quotation` (`quotation_id`),
  KEY `idx_quotation_item_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报价明细表';

-- 5.3 报价版本快照表
CREATE TABLE IF NOT EXISTS `quotation_version` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `quotation_id` BIGINT NOT NULL COMMENT '报价 ID',
  `version_no` INT NOT NULL COMMENT '版本号',
  `version_type` VARCHAR(16) NOT NULL DEFAULT 'MANUAL' COMMENT '版本类型：MANUAL/SUBMIT/APPROVE/CONVERT',
  `snapshot` JSON NOT NULL COMMENT '完整快照',
  `change_summary` VARCHAR(512) DEFAULT NULL COMMENT '变更摘要',
  `created_by` BIGINT NOT NULL COMMENT '创建人',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quotation_version` (`quotation_id`, `version_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报价版本快照表';

-- 5.4 报价分享表
CREATE TABLE IF NOT EXISTS `quotation_share` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `quotation_id` BIGINT NOT NULL COMMENT '报价 ID',
  `token` VARCHAR(64) NOT NULL COMMENT '随机 Token，唯一',
  `expires_at` DATETIME NOT NULL COMMENT '过期时间',
  `max_visits` INT NOT NULL DEFAULT 50 COMMENT '最大访问次数',
  `visit_count` INT NOT NULL DEFAULT 0 COMMENT '已访问次数',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0 失效 / 1 有效',
  `created_by` BIGINT NOT NULL COMMENT '创建人',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quotation_share_token` (`token`),
  KEY `idx_quotation_share_quotation` (`quotation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报价分享表';

-- ============================================================
-- 6. 审批模块（3 张表）
-- ============================================================

-- 6.1 折扣策略表
CREATE TABLE IF NOT EXISTS `discount_policy` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_code` VARCHAR(16) NOT NULL COMMENT '角色码，唯一',
  `self_approve_rate` DECIMAL(4,3) NOT NULL DEFAULT 0.950 COMMENT '自主折扣下限',
  `first_approver_role` VARCHAR(16) NOT NULL DEFAULT 'MANAGER' COMMENT '一级审批角色',
  `second_threshold_rate` DECIMAL(4,3) NOT NULL DEFAULT 0.800 COMMENT '二级审批触发下限',
  `second_approver_role` VARCHAR(16) NOT NULL DEFAULT 'ADMIN' COMMENT '二级审批角色',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0 禁用 / 1 启用',
  `updated_by` BIGINT DEFAULT NULL COMMENT '最后修改人',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_discount_policy_role` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='折扣策略表';

-- 6.2 审批流表
CREATE TABLE IF NOT EXISTS `approval_flow` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `biz_type` VARCHAR(32) NOT NULL DEFAULT 'QUOTATION' COMMENT '业务类型',
  `biz_id` BIGINT NOT NULL COMMENT '业务 ID',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人',
  `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '审批流状态：PENDING/APPROVED/REJECTED/TIMEOUT',
  `current_step` INT NOT NULL DEFAULT 1 COMMENT '当前步骤',
  `total_steps` INT NOT NULL DEFAULT 1 COMMENT '总步骤',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_approval_flow_biz` (`biz_type`, `biz_id`),
  KEY `idx_approval_flow_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审批流表';

-- 6.3 审批任务表
CREATE TABLE IF NOT EXISTS `approval_task` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `flow_id` BIGINT NOT NULL COMMENT '审批流 ID',
  `step_no` INT NOT NULL COMMENT '第几级',
  `approver_role` VARCHAR(16) NOT NULL COMMENT '审批角色',
  `approver_id` BIGINT NOT NULL COMMENT '审批人',
  `action` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '审批动作：PENDING/APPROVED/REJECTED/TIMEOUT',
  `comment` VARCHAR(512) DEFAULT NULL COMMENT '意见',
  `deadline` DATETIME DEFAULT NULL COMMENT '截止时间',
  `acted_at` DATETIME DEFAULT NULL COMMENT '处理时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_approval_task_flow` (`flow_id`),
  KEY `idx_approval_task_approver` (`approver_id`, `action`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审批任务表';

-- ============================================================
-- 7. 订单模块（2 张表）
-- ============================================================

-- 7.1 订单表
CREATE TABLE IF NOT EXISTS `biz_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_no` VARCHAR(32) NOT NULL COMMENT '订单号，唯一',
  `quotation_id` BIGINT NOT NULL COMMENT '报价 ID',
  `quotation_version_id` BIGINT NOT NULL COMMENT '转单时版本 ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户 ID',
  `total_amount` DECIMAL(12,2) NOT NULL COMMENT '订单金额',
  `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '订单状态：PENDING/CONFIRMED/SHIPPED/COMPLETED/CANCELLED',
  `remark` VARCHAR(512) DEFAULT NULL COMMENT '备注',
  `created_by` BIGINT NOT NULL COMMENT '创建人',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '软删除：0 正常 / 1 已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_biz_order_no` (`order_no`),
  KEY `idx_biz_order_customer` (`customer_id`),
  KEY `idx_biz_order_status` (`status`),
  KEY `idx_biz_order_quotation` (`quotation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单表';

-- 7.2 订单明细表
CREATE TABLE IF NOT EXISTS `biz_order_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id` BIGINT NOT NULL COMMENT '订单 ID',
  `product_id` BIGINT NOT NULL COMMENT '商品 ID',
  `product_name` VARCHAR(128) NOT NULL COMMENT '名称快照',
  `unit` VARCHAR(16) NOT NULL COMMENT '单位',
  `qty` INT NOT NULL COMMENT '数量',
  `unit_price` DECIMAL(12,2) NOT NULL COMMENT '成交单价',
  `subtotal` DECIMAL(12,2) NOT NULL COMMENT '小计',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_biz_order_item_order` (`order_id`),
  KEY `idx_biz_order_item_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单明细表';

-- ============================================================
-- 8. 通知模块（1 张表）
-- ============================================================

CREATE TABLE IF NOT EXISTS `notification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '接收人',
  `title` VARCHAR(128) NOT NULL COMMENT '标题',
  `content` VARCHAR(512) NOT NULL COMMENT '内容',
  `type` VARCHAR(24) NOT NULL COMMENT '通知类型：APPROVAL_TODO/APPROVAL_RESULT/SYSTEM',
  `biz_type` VARCHAR(32) DEFAULT NULL COMMENT '业务类型',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务 ID',
  `read_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '已读标记：0 未读 / 1 已读',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_notification_user_read` (`user_id`, `read_flag`),
  KEY `idx_notification_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内通知表';

-- ============================================================
-- 9. AI 模块（7 张表）
-- ============================================================

-- 9.1 AI 会话表
CREATE TABLE IF NOT EXISTS `ai_conversation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '用户',
  `customer_id` BIGINT DEFAULT NULL COMMENT '关联客户',
  `title` VARCHAR(128) NOT NULL COMMENT '会话标题（首条消息摘要）',
  `status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/ARCHIVED',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_ai_conversation_user_created` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 会话表';

-- 9.2 AI 消息表
CREATE TABLE IF NOT EXISTS `ai_message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `conversation_id` BIGINT NOT NULL COMMENT '会话 ID',
  `role` VARCHAR(16) NOT NULL COMMENT '角色：user/assistant/system',
  `content` TEXT NOT NULL COMMENT '内容',
  `stage` VARCHAR(24) DEFAULT NULL COMMENT '阶段：parse/clarify/retrieve/compose/validate/done/error',
  `evidence` JSON DEFAULT NULL COMMENT '召回商品、分数、rerank 结果',
  `tokens` INT DEFAULT NULL COMMENT 'Token 数',
  `feedback` TINYINT DEFAULT NULL COMMENT '反馈：1 赞 / -1 踩',
  `feedback_reason` VARCHAR(255) DEFAULT NULL COMMENT '点踩原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_ai_message_conversation` (`conversation_id`),
  KEY `idx_ai_message_feedback` (`feedback`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 消息表';

-- 9.3 AI 知识文档表
CREATE TABLE IF NOT EXISTS `ai_kb_doc` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title` VARCHAR(128) NOT NULL COMMENT '文档标题',
  `source_type` VARCHAR(16) NOT NULL COMMENT '来源类型：PRODUCT/MANUAL/FAQ/QUOTE',
  `source_id` BIGINT DEFAULT NULL COMMENT '商品/报价 ID',
  `file_url` VARCHAR(512) DEFAULT NULL COMMENT '原文件 URL',
  `status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '索引状态：PENDING/INDEXING/READY/FAILED',
  `chunk_count` INT NOT NULL DEFAULT 0 COMMENT '分块数',
  `error_msg` VARCHAR(512) DEFAULT NULL COMMENT '失败原因',
  `created_by` BIGINT NOT NULL COMMENT '创建人',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_ai_kb_doc_status` (`status`),
  KEY `idx_ai_kb_doc_source` (`source_type`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 知识文档表';

-- 9.4 AI 知识分块表
CREATE TABLE IF NOT EXISTS `ai_kb_chunk` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `doc_id` BIGINT NOT NULL COMMENT '文档 ID',
  `chunk_no` INT NOT NULL COMMENT '块序号',
  `content` TEXT NOT NULL COMMENT '文本内容',
  `product_id` BIGINT DEFAULT NULL COMMENT '关联商品',
  `qdrant_point_id` VARCHAR(64) DEFAULT NULL COMMENT 'Qdrant 点 ID',
  `token_count` INT DEFAULT NULL COMMENT 'Token 数',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ai_kb_chunk` (`doc_id`, `chunk_no`),
  KEY `idx_ai_kb_chunk_product` (`product_id`),
  KEY `idx_ai_kb_chunk_qdrant` (`qdrant_point_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 知识分块表';

-- 9.5 AI 评测用例表
CREATE TABLE IF NOT EXISTS `ai_eval_case` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `query` VARCHAR(512) NOT NULL COMMENT '用户问题',
  `expected_product_ids` JSON NOT NULL COMMENT '期望商品 ID 数组',
  `category` VARCHAR(24) NOT NULL COMMENT '评测类别：EXACT_MODEL/FUZZY_NEED/BUDGET/COMBO/NO_MATCH',
  `difficulty` VARCHAR(8) NOT NULL DEFAULT 'MEDIUM' COMMENT '难度：EASY/MEDIUM/HARD',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0 禁用 / 1 启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_ai_eval_case_category` (`category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 评测用例表';

-- 9.6 AI 评测运行表
CREATE TABLE IF NOT EXISTS `ai_eval_run` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `case_id` BIGINT NOT NULL COMMENT '用例 ID',
  `top5` JSON NOT NULL COMMENT 'Top5 结果',
  `recall_at5` DECIMAL(4,3) NOT NULL DEFAULT 0.000 COMMENT 'Recall@5',
  `mrr` DECIMAL(4,3) NOT NULL DEFAULT 0.000 COMMENT 'MRR',
  `latency_ms` INT NOT NULL DEFAULT 0 COMMENT '耗时（毫秒）',
  `model` VARCHAR(64) DEFAULT NULL COMMENT '模型标识',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '运行时间',
  PRIMARY KEY (`id`),
  KEY `idx_ai_eval_run_case` (`case_id`),
  KEY `idx_ai_eval_run_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI 评测运行表';

-- 9.7 AI Bad Case 表
CREATE TABLE IF NOT EXISTS `ai_bad_case` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `message_id` BIGINT NOT NULL COMMENT 'AI 消息 ID',
  `conversation_id` BIGINT NOT NULL COMMENT '会话 ID',
  `reason` VARCHAR(255) NOT NULL COMMENT '原因',
  `status` VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT '状态：OPEN/PROCESSING/RESOLVED/IGNORED',
  `handler_id` BIGINT DEFAULT NULL COMMENT '处理人',
  `resolution` VARCHAR(512) DEFAULT NULL COMMENT '处理结果',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_ai_bad_case_status` (`status`),
  KEY `idx_ai_bad_case_message` (`message_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI Bad Case 表';

-- ============================================================
-- 完成
-- ============================================================
-- 共创建 30 张表：
-- 系统模块：6 张（sys_user, sys_role, sys_permission, sys_role_permission, sys_dict, sys_operation_log）
-- 商品模块：4 张（product_category, product, product_price_tier, product_price_history）
-- 客户模块：3 张（customer, follow_up, opportunity）
-- 报价模块：4 张（quotation, quotation_item, quotation_version, quotation_share）
-- 审批模块：3 张（discount_policy, approval_flow, approval_task）
-- 订单模块：2 张（biz_order, biz_order_item）
-- 通知模块：1 张（notification）
-- AI 模块：7 张（ai_conversation, ai_message, ai_kb_doc, ai_kb_chunk, ai_eval_case, ai_eval_run, ai_bad_case）
