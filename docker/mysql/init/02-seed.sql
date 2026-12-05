-- 智选报价云种子数据脚本
-- 版本：v1.1
-- 日期：2026-12-05
-- 说明：初始化角色、权限、管理员、展示账号、商品分类、折扣策略、字典等基础数据
-- 执行前提：已执行 01-init.sql 创建表结构
-- 幂等：所有 INSERT 使用 INSERT IGNORE，可重复执行

USE `smartquote`;

-- ============================================================
-- 1. 角色数据
-- VIEWER 为只读展示角色：仅分配查看类权限，写接口由后端统一拒绝
-- ============================================================
INSERT IGNORE INTO `sys_role` (`code`, `name`, `description`, `status`) VALUES
('CUSTOMER', '客户', '外部客户，可查看报价和订单', 1),
('SALES', '销售', '销售人员，可创建报价、管理客户', 1),
('MANAGER', '主管', '销售主管，可审批折扣、查看团队数据', 1),
('ADMIN', '管理员', '系统管理员，拥有全部权限', 1),
('VIEWER', '只读访客', '演示账号专用，仅可查看数据，不能执行任何写操作', 1);

-- ============================================================
-- 2. 初始账号（仅两个）
-- admin / admin@wys_4869  管理员，全部权限
-- demo  / Demo@123456     展示账号，只读
-- 密码为 BCrypt 哈希，上线前请修改为强密码
-- ============================================================
INSERT IGNORE INTO `sys_user` (`username`, `password`, `name`, `phone`, `role_code`, `status`) VALUES
('admin', '$2b$10$osjB07ob0wlDchvQWz7xB.AUrvbpu6tjxU8sUstUgj.OzAgx6U6Nu', '系统管理员', '13800000000', 'ADMIN', 1),
('demo',  '$2b$10$3LYNraun3u8JDRi23PL3E.ogTToiIuWfrI2lw5J.jgOnKmkPIWwRe', '演示账号',   '13800000001', 'VIEWER', 1);

-- ============================================================
-- 3. 权限数据
-- ============================================================
INSERT IGNORE INTO `sys_permission` (`code`, `name`, `type`, `parent_id`, `path`, `sort`) VALUES
-- 报价模块
('quotation:view', '查看报价', 'API', 0, '/api/v1/quotations', 100),
('quotation:create', '创建报价', 'API', 0, '/api/v1/quotations', 101),
('quotation:update', '编辑报价', 'API', 0, '/api/v1/quotations/{id}', 102),
('quotation:delete', '删除报价', 'API', 0, '/api/v1/quotations/{id}', 103),
('quotation:submit', '提交审批', 'API', 0, '/api/v1/quotations/{id}/submit-approval', 104),
('quotation:convert', '转订单', 'API', 0, '/api/v1/quotations/{id}/convert-order', 105),
('quotation:export', '导出报价', 'API', 0, '/api/v1/quotations/{id}/export', 106),
('quotation:share', '分享报价', 'API', 0, '/api/v1/quotations/{id}/share', 107),

-- 审批模块
('approval:view', '查看审批', 'API', 0, '/api/v1/approvals/todo', 200),
('approval:approve', '审批通过', 'API', 0, '/api/v1/approvals/{taskId}/approve', 201),
('approval:reject', '审批驳回', 'API', 0, '/api/v1/approvals/{taskId}/reject', 202),
('approval:policy', '折扣策略管理', 'API', 0, '/api/v1/discount-policies', 203),

-- 商品模块
('product:view', '查看商品', 'API', 0, '/api/v1/products', 300),
('product:create', '创建商品', 'API', 0, '/api/v1/products', 301),
('product:update', '编辑商品', 'API', 0, '/api/v1/products/{id}', 302),
('product:delete', '删除商品', 'API', 0, '/api/v1/products/{id}', 303),
('product:import', '导入商品', 'API', 0, '/api/v1/products/import', 304),
('product:export', '导出商品', 'API', 0, '/api/v1/products/export-template', 305),
('product:category', '分类管理', 'API', 0, '/api/v1/categories', 306),

-- 客户模块
('customer:view', '查看客户', 'API', 0, '/api/v1/customers', 400),
('customer:create', '创建客户', 'API', 0, '/api/v1/customers', 401),
('customer:update', '编辑客户', 'API', 0, '/api/v1/customers/{id}', 402),
('customer:delete', '删除客户', 'API', 0, '/api/v1/customers/{id}', 403),
('customer:follow', '跟进记录', 'API', 0, '/api/v1/customers/{id}/follow-ups', 404),
('customer:opportunity', '商机管理', 'API', 0, '/api/v1/opportunities', 405),

-- 订单模块
('order:view', '查看订单', 'API', 0, '/api/v1/orders', 500),
('order:update', '更新订单状态', 'API', 0, '/api/v1/orders/{id}/status', 501),
('order:export', '导出订单', 'API', 0, '/api/v1/orders/{id}/export', 502),

-- 大屏模块
('dashboard:view', '查看大屏', 'API', 0, '/api/v1/dashboard/overview', 600),
('dashboard:personal', '个人看板', 'API', 0, '/api/v1/dashboard/my-summary', 601),

-- 系统模块
('system:user', '用户管理', 'API', 0, '/api/v1/users', 700),
('system:role', '角色管理', 'API', 0, '/api/v1/roles', 701),
('system:log', '日志查看', 'API', 0, '/api/v1/logs', 702),
('system:dict', '字典管理', 'API', 0, '/api/v1/dicts', 703),

-- AI 模块
('ai:chat', 'AI 对话', 'API', 0, '/ai-api/v1/chat', 800),
('ai:conversation', '会话管理', 'API', 0, '/ai-api/v1/conversations', 801),
('ai:kb', '知识库管理', 'API', 0, '/ai-api/v1/kb/docs', 802),
('ai:eval', '评测管理', 'API', 0, '/ai-api/v1/eval', 803),
('ai:badcase', 'Bad Case 管理', 'API', 0, '/ai-api/v1/bad-cases', 804);

-- ============================================================
-- 4. 角色权限关联
-- ADMIN 拥有全部权限
-- ============================================================
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `permission_id`)
SELECT 'ADMIN', `id` FROM `sys_permission`;

-- MANAGER 权限（除系统管理外全部）
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `permission_id`)
SELECT 'MANAGER', `id` FROM `sys_permission`
WHERE `code` NOT LIKE 'system:%' OR `code` = 'system:dict';

-- SALES 权限（基础业务权限）
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `permission_id`)
SELECT 'SALES', `id` FROM `sys_permission`
WHERE `code` IN (
  'quotation:view', 'quotation:create', 'quotation:update', 'quotation:delete',
  'quotation:submit', 'quotation:convert', 'quotation:export', 'quotation:share',
  'product:view', 'product:export',
  'customer:view', 'customer:create', 'customer:update', 'customer:follow', 'customer:opportunity',
  'order:view', 'order:export',
  'dashboard:personal',
  'ai:chat', 'ai:conversation'
);

-- CUSTOMER 权限（仅查看）
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `permission_id`)
SELECT 'CUSTOMER', `id` FROM `sys_permission`
WHERE `code` IN ('quotation:view', 'order:view', 'product:view');

-- VIEWER 权限（严格只读）
-- 只分配查看类权限；不含任何 create/update/delete/submit/approve/share 权限
-- ai:chat / ai:conversation 允许使用 AI 演示，但仅写入 AI 会话相关表
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `permission_id`)
SELECT 'VIEWER', `id` FROM `sys_permission`
WHERE `code` IN (
  'quotation:view',
  'product:view',
  'customer:view',
  'order:view',
  'dashboard:view',
  'dashboard:personal',
  'ai:chat',
  'ai:conversation',
  'system:dict'
);

-- ============================================================
-- 5. 商品分类
-- ============================================================
INSERT IGNORE INTO `product_category` (`parent_id`, `name`, `sort`, `status`) VALUES
(0, '软件系统', 1, 1),
(0, '智能考训设备', 2, 1),
(0, '配套服务', 3, 1);

-- ============================================================
-- 6. 折扣策略
-- ============================================================
INSERT IGNORE INTO `discount_policy` (`role_code`, `self_approve_rate`, `first_approver_role`, `second_threshold_rate`, `second_approver_role`, `status`) VALUES
('SALES', 0.950, 'MANAGER', 0.800, 'ADMIN', 1),
('MANAGER', 0.850, 'ADMIN', 0.700, 'ADMIN', 1);

-- ============================================================
-- 7. 字典数据
-- ============================================================

-- 7.1 商品单位
INSERT IGNORE INTO `sys_dict` (`dict_type`, `dict_key`, `dict_label`, `sort`, `status`) VALUES
('product_unit', '套', '套', 1, 1),
('product_unit', '台', '台', 2, 1),
('product_unit', '个', '个', 3, 1),
('product_unit', '件', '件', 4, 1),
('product_unit', '项', '项', 5, 1),
('product_unit', '人天', '人天', 6, 1);

-- 7.2 客户等级
INSERT IGNORE INTO `sys_dict` (`dict_type`, `dict_key`, `dict_label`, `sort`, `status`) VALUES
('customer_level', 'A', '重点客户', 1, 1),
('customer_level', 'B', '普通客户', 2, 1),
('customer_level', 'C', '潜在客户', 3, 1);

-- 7.3 商机阶段
INSERT IGNORE INTO `sys_dict` (`dict_type`, `dict_key`, `dict_label`, `sort`, `status`) VALUES
('opportunity_stage', 'INITIAL', '初步接触', 1, 1),
('opportunity_stage', 'NEED_CONFIRMED', '需求确认', 2, 1),
('opportunity_stage', 'QUOTING', '报价中', 3, 1),
('opportunity_stage', 'WON', '赢单', 4, 1),
('opportunity_stage', 'LOST', '输单', 5, 1);

-- 7.4 跟进类型
INSERT IGNORE INTO `sys_dict` (`dict_type`, `dict_key`, `dict_label`, `sort`, `status`) VALUES
('follow_up_type', 'PHONE', '电话', 1, 1),
('follow_up_type', 'VISIT', '拜访', 2, 1),
('follow_up_type', 'WECHAT', '微信', 3, 1),
('follow_up_type', 'EMAIL', '邮件', 4, 1),
('follow_up_type', 'OTHER', '其他', 5, 1);

-- 7.5 报价状态
INSERT IGNORE INTO `sys_dict` (`dict_type`, `dict_key`, `dict_label`, `sort`, `status`) VALUES
('quotation_status', 'DRAFT', '草稿', 1, 1),
('quotation_status', 'PENDING', '待审批', 2, 1),
('quotation_status', 'APPROVED', '已通过', 3, 1),
('quotation_status', 'REJECTED', '已驳回', 4, 1),
('quotation_status', 'TIMEOUT', '已超时', 5, 1),
('quotation_status', 'CONVERTED', '已转单', 6, 1),
('quotation_status', 'EXPIRED', '已过期', 7, 1);

-- 7.6 订单状态
INSERT IGNORE INTO `sys_dict` (`dict_type`, `dict_key`, `dict_label`, `sort`, `status`) VALUES
('order_status', 'PENDING', '待确认', 1, 1),
('order_status', 'CONFIRMED', '已确认', 2, 1),
('order_status', 'SHIPPED', '已发货', 3, 1),
('order_status', 'COMPLETED', '已完成', 4, 1),
('order_status', 'CANCELLED', '已取消', 5, 1);

-- 7.7 通知类型
INSERT IGNORE INTO `sys_dict` (`dict_type`, `dict_key`, `dict_label`, `sort`, `status`) VALUES
('notification_type', 'APPROVAL_TODO', '待审批提醒', 1, 1),
('notification_type', 'APPROVAL_RESULT', '审批结果', 2, 1),
('notification_type', 'SYSTEM', '系统通知', 3, 1);

-- ============================================================
-- 完成
-- ============================================================
-- 种子数据统计：
-- 角色：5 个（CUSTOMER/SALES/MANAGER/ADMIN/VIEWER）
-- 账号：2 个（admin 管理员 / demo 只读展示）
-- 权限：39 个
-- 商品分类：3 个（软件系统、智能考训设备、配套服务）
-- 折扣策略：2 条（SALES/MANAGER）
-- 字典：7 组，共 34 项
