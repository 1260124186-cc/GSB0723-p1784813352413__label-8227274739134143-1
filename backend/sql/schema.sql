-- =====================================================
-- 隐患排查系统数据库脚本
-- 数据库: MySQL 8.0+
-- 字符集: utf8mb4
-- =====================================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS hazard_inspection 
DEFAULT CHARACTER SET utf8mb4 
DEFAULT COLLATE utf8mb4_general_ci;

USE hazard_inspection;

-- =====================================================
-- 1. 用户表 - 小程序用户
-- =====================================================
DROP TABLE IF EXISTS `t_user`;
CREATE TABLE `t_user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    `openid` VARCHAR(64) NOT NULL COMMENT '微信OpenID',
    `union_id` VARCHAR(64) DEFAULT NULL COMMENT '微信UnionID',
    `nickname` VARCHAR(64) DEFAULT NULL COMMENT '昵称',
    `avatar` VARCHAR(512) DEFAULT NULL COMMENT '头像URL',
    `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    `level` TINYINT NOT NULL DEFAULT 1 COMMENT '用户层级(1-5级)',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0禁用 1启用)',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_openid` (`openid`),
    KEY `idx_level` (`level`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- =====================================================
-- 2. 管理员表 - Web后台管理员
-- =====================================================
DROP TABLE IF EXISTS `t_admin`;
CREATE TABLE `t_admin` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '管理员ID',
    `username` VARCHAR(64) NOT NULL COMMENT '用户名',
    `password` VARCHAR(128) NOT NULL COMMENT '密码(BCrypt加密)',
    `name` VARCHAR(64) DEFAULT NULL COMMENT '姓名',
    `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0禁用 1启用)',
    `last_login_time` DATETIME DEFAULT NULL COMMENT '最后登录时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员表';

-- 插入默认管理员 (密码: admin123)
-- BCrypt加密后的密码,可使用 https://bcrypt-generator.com/ 生成
-- 密码: admin123 (使用BCrypt加密)
INSERT INTO `t_admin` (`username`, `password`, `name`, `status`) VALUES 
('admin', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '系统管理员', 1);

-- =====================================================
-- 3. 隐患表 - 核心业务表
-- =====================================================
DROP TABLE IF EXISTS `t_hazard`;
CREATE TABLE `t_hazard` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '隐患ID',
    `hazard_no` VARCHAR(32) NOT NULL COMMENT '隐患编号(HD+年月日+序号)',
    `reporter_id` BIGINT NOT NULL COMMENT '上报人ID',
    `description` VARCHAR(1000) NOT NULL COMMENT '隐患描述',
    `ai_analysis` TEXT DEFAULT NULL COMMENT 'AI分析结果(JSON格式)',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '状态(0待处理 1已推送 2整改中 3待复查 4待验收 5已闭环 6已驳回)',
    `current_level` TINYINT NOT NULL DEFAULT 1 COMMENT '当前处理层级',
    `assignee_id` BIGINT DEFAULT NULL COMMENT '当前处理人ID',
    `rectify_desc` VARCHAR(1000) DEFAULT NULL COMMENT '整改说明',
    `rectify_time` DATETIME DEFAULT NULL COMMENT '整改时间',
    `rectify_user_id` BIGINT DEFAULT NULL COMMENT '整改人ID',
    `review_result` TINYINT DEFAULT NULL COMMENT '复查结果(0不通过 1通过)',
    `review_remark` VARCHAR(500) DEFAULT NULL COMMENT '复查备注',
    `review_user_id` BIGINT DEFAULT NULL COMMENT '复查人ID',
    `review_time` DATETIME DEFAULT NULL COMMENT '复查时间',
    `accept_result` TINYINT DEFAULT NULL COMMENT '验收结果(0不通过 1通过)',
    `accept_remark` VARCHAR(500) DEFAULT NULL COMMENT '验收备注',
    `accept_user_id` BIGINT DEFAULT NULL COMMENT '验收人ID',
    `accept_time` DATETIME DEFAULT NULL COMMENT '验收时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_hazard_no` (`hazard_no`),
    KEY `idx_reporter_id` (`reporter_id`),
    KEY `idx_status` (`status`),
    KEY `idx_current_level` (`current_level`),
    KEY `idx_assignee_id` (`assignee_id`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患表';

-- =====================================================
-- 4. 隐患图片表
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_image`;
CREATE TABLE `t_hazard_image` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '图片ID',
    `hazard_id` BIGINT NOT NULL COMMENT '隐患ID',
    `image_url` VARCHAR(512) NOT NULL COMMENT '图片URL',
    `type` TINYINT NOT NULL DEFAULT 1 COMMENT '类型(1上报图片 2整改图片)',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_hazard_id` (`hazard_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患图片表';

-- =====================================================
-- 5. 法规表 - 存储安全法规条款
-- =====================================================
DROP TABLE IF EXISTS `t_regulation`;
CREATE TABLE `t_regulation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '法规ID',
    `code` VARCHAR(64) NOT NULL COMMENT '法规编号',
    `title` VARCHAR(256) NOT NULL COMMENT '法规标题',
    `content` TEXT NOT NULL COMMENT '法规内容',
    `category` VARCHAR(64) DEFAULT NULL COMMENT '分类(设备安全/消防安全/作业安全等)',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0禁用 1启用)',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`),
    KEY `idx_category` (`category`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='法规表';

-- 插入示例法规数据
INSERT INTO `t_regulation` (`code`, `title`, `content`, `category`, `sort_order`) VALUES
('AQ-001', '安全帽佩戴规定', '作业人员进入生产区域必须正确佩戴安全帽，安全帽应符合GB 2811标准要求。', '作业安全', 1),
('AQ-002', '安全带使用规定', '高处作业(2米及以上)必须系挂安全带，安全带应高挂低用，不得将安全带系挂在不牢固物体上。', '作业安全', 2),
('AQ-003', '防护手套佩戴规定', '接触化学品、高温、锐器等作业必须佩戴相应防护手套。', '作业安全', 3),
('XF-001', '消防通道畅通要求', '消防通道必须保持畅通，严禁堆放任何物品，通道宽度不得小于1.2米。', '消防安全', 4),
('XF-002', '灭火器配置要求', '灭火器应放置在明显且便于取用的位置，不得被遮挡，压力表指针应在绿色区域。', '消防安全', 5),
('XF-003', '易燃物品存放规定', '易燃易爆物品应存放在专用仓库，远离火源、热源，并设置明显警示标志。', '消防安全', 6),
('SB-001', '设备安全防护装置', '转动设备必须安装防护罩，严禁在运行中拆除安全防护装置。', '设备安全', 7),
('SB-002', '设备检修挂牌制度', '设备检修前必须切断电源并挂"禁止合闸"警示牌，由检修人员保管钥匙。', '设备安全', 8),
('SB-003', '压力容器安全要求', '压力容器必须定期检验，安全阀、压力表应定期校验，超压报警装置应灵敏可靠。', '设备安全', 9),
('DQ-001', '电气作业规定', '电气作业必须持证上岗，严禁带电作业，作业前必须验电确认无电。', '电气安全', 10),
('DQ-002', '临时用电规定', '临时用电必须办理审批手续，使用合格的电缆和接线盒，严禁私拉乱接。', '电气安全', 11),
('HX-001', '化学品存储规定', '化学品必须分类存放，相互禁忌的化学品不得混存，容器应有清晰标签。', '化学品安全', 12),
('HX-002', '化学品泄漏处置', '发现化学品泄漏应立即报告，按应急预案处置，做好个人防护。', '化学品安全', 13);

-- =====================================================
-- 6. 隐患-法规关联表
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_regulation`;
CREATE TABLE `t_hazard_regulation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `hazard_id` BIGINT NOT NULL COMMENT '隐患ID',
    `regulation_id` BIGINT NOT NULL COMMENT '法规ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_hazard_regulation` (`hazard_id`, `regulation_id`),
    KEY `idx_regulation_id` (`regulation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患-法规关联表';

-- =====================================================
-- 7. 隐患操作日志表
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_log`;
CREATE TABLE `t_hazard_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    `hazard_id` BIGINT NOT NULL COMMENT '隐患ID',
    `user_id` BIGINT NOT NULL COMMENT '操作人ID',
    `user_name` VARCHAR(64) DEFAULT NULL COMMENT '操作人姓名',
    `action` VARCHAR(32) NOT NULL COMMENT '操作类型(CREATE/PUSH/RECTIFY/REVIEW/ACCEPT/REJECT)',
    `from_status` TINYINT DEFAULT NULL COMMENT '原状态',
    `to_status` TINYINT DEFAULT NULL COMMENT '新状态',
    `content` VARCHAR(500) DEFAULT NULL COMMENT '操作内容',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_hazard_id` (`hazard_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患操作日志表';

-- =====================================================
-- 8. 系统操作日志表
-- =====================================================
DROP TABLE IF EXISTS `t_operation_log`;
CREATE TABLE `t_operation_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    `user_id` BIGINT DEFAULT NULL COMMENT '操作人ID',
    `user_name` VARCHAR(64) DEFAULT NULL COMMENT '操作人名称',
    `user_type` VARCHAR(16) DEFAULT NULL COMMENT '用户类型(ADMIN/USER)',
    `module` VARCHAR(64) DEFAULT NULL COMMENT '操作模块',
    `action` VARCHAR(64) DEFAULT NULL COMMENT '操作类型',
    `content` TEXT DEFAULT NULL COMMENT '操作内容',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `ip` VARCHAR(64) DEFAULT NULL COMMENT 'IP地址',
    `user_agent` VARCHAR(512) DEFAULT NULL COMMENT 'User-Agent',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_module` (`module`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统操作日志表';

-- 修改 remark 字段为 TEXT 类型以支持更长内容
ALTER TABLE `t_operation_log` MODIFY COLUMN `remark` TEXT DEFAULT NULL COMMENT '备注';

-- =====================================================
-- 9. 订阅消息记录表
-- =====================================================
DROP TABLE IF EXISTS `t_subscribe_message`;
CREATE TABLE `t_subscribe_message` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `user_id` BIGINT NOT NULL COMMENT '接收用户ID',
    `openid` VARCHAR(64) NOT NULL COMMENT '用户OpenID',
    `template_id` VARCHAR(64) NOT NULL COMMENT '模板ID',
    `hazard_id` BIGINT DEFAULT NULL COMMENT '关联隐患ID',
    `data` TEXT DEFAULT NULL COMMENT '消息数据(JSON)',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '发送状态(0待发送 1已发送 2发送失败)',
    `error_msg` VARCHAR(500) DEFAULT NULL COMMENT '错误信息',
    `send_time` DATETIME DEFAULT NULL COMMENT '发送时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_hazard_id` (`hazard_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订阅消息记录表';

-- =====================================================
-- 10. 隐患编号序列表
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_sequence`;
CREATE TABLE `t_hazard_sequence` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `date_key` VARCHAR(8) NOT NULL COMMENT '日期键(yyyyMMdd)',
    `current_seq` INT NOT NULL DEFAULT 0 COMMENT '当前序号',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_date_key` (`date_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患编号序列表';
