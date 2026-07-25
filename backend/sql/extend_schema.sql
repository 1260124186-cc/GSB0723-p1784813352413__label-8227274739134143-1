-- =====================================================
-- 隐患排查系统数据库扩展脚本
-- 扩展功能：厂区、类型、严重度、审批流
-- =====================================================

USE hazard_inspection;

-- =====================================================
-- 1. 扩展隐患表 - 添加厂区、类型、严重度字段
-- =====================================================
ALTER TABLE `t_hazard`
ADD COLUMN `factory_area` VARCHAR(64) DEFAULT NULL COMMENT '厂区' AFTER `reporter_id`,
ADD COLUMN `hazard_type` VARCHAR(64) DEFAULT NULL COMMENT '隐患类型(设备安全/消防安全/作业安全等)' AFTER `factory_area`,
ADD COLUMN `severity` TINYINT DEFAULT 1 COMMENT '严重度(1一般 2较大 3重大 4特别重大)' AFTER `hazard_type`,
ADD COLUMN `approval_status` TINYINT DEFAULT 0 COMMENT '审批状态(0无需审批 1待审批 2审批中 3已通过 4已驳回)' AFTER `severity`,
ADD COLUMN `approval_level` TINYINT DEFAULT 0 COMMENT '当前审批层级' AFTER `approval_status`,
ADD COLUMN `close_duration` INT DEFAULT NULL COMMENT '闭环时长(小时)' AFTER `accept_time`,
ADD INDEX `idx_factory_area` (`factory_area`),
ADD INDEX `idx_hazard_type` (`hazard_type`),
ADD INDEX `idx_severity` (`severity`),
ADD INDEX `idx_approval_status` (`approval_status`);

-- =====================================================
-- 2. 创建审批流记录表
-- =====================================================
DROP TABLE IF EXISTS `t_approval_record`;
CREATE TABLE `t_approval_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    `hazard_id` BIGINT NOT NULL COMMENT '隐患ID',
    `approval_level` TINYINT NOT NULL COMMENT '审批层级',
    `approver_id` BIGINT NOT NULL COMMENT '审批人ID',
    `approver_name` VARCHAR(64) DEFAULT NULL COMMENT '审批人姓名',
    `approval_result` TINYINT NOT NULL COMMENT '审批结果(1通过 2驳回)',
    `approval_remark` VARCHAR(500) DEFAULT NULL COMMENT '审批备注',
    `approval_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审批时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_hazard_id` (`hazard_id`),
    KEY `idx_approver_id` (`approver_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批流记录表';

-- =====================================================
-- 3. 创建审批流配置表
-- =====================================================
DROP TABLE IF EXISTS `t_approval_config`;
CREATE TABLE `t_approval_config` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '配置ID',
    `severity` TINYINT NOT NULL COMMENT '严重度(1一般 2较大 3重大 4特别重大)',
    `approval_level` TINYINT NOT NULL COMMENT '审批层级(1-5级)',
    `required_level` TINYINT NOT NULL COMMENT '需要的用户层级',
    `level_name` VARCHAR(32) DEFAULT NULL COMMENT '层级名称',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0禁用 1启用)',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_severity_level` (`severity`, `approval_level`),
    KEY `idx_severity` (`severity`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批流配置表';

-- =====================================================
-- 4. 插入审批流配置数据
-- =====================================================
INSERT INTO `t_approval_config` (`severity`, `approval_level`, `required_level`, `level_name`, `sort_order`, `status`) VALUES
-- 一般隐患(1) - 无需审批
-- 较大隐患(2) - 1级审批
(2, 1, 3, '车间主任', 1, 1),
-- 重大隐患(3) - 2级审批
(3, 1, 3, '车间主任', 1, 1),
(3, 2, 4, '安全主管', 2, 1),
-- 特别重大隐患(4) - 3级审批
(4, 1, 3, '车间主任', 1, 1),
(4, 2, 4, '安全主管', 2, 1),
(4, 3, 5, '厂长/经理', 3, 1);

-- =====================================================
-- 5. 创建厂区配置表
-- =====================================================
DROP TABLE IF EXISTS `t_factory_area`;
CREATE TABLE `t_factory_area` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '厂区ID',
    `area_code` VARCHAR(32) NOT NULL COMMENT '厂区编码',
    `area_name` VARCHAR(64) NOT NULL COMMENT '厂区名称',
    `description` VARCHAR(255) DEFAULT NULL COMMENT '描述',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0禁用 1启用)',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_area_code` (`area_code`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='厂区配置表';

-- =====================================================
-- 6. 插入示例厂区数据
-- =====================================================
INSERT INTO `t_factory_area` (`area_code`, `area_name`, `description`, `sort_order`, `status`) VALUES
('FA001', '一厂区', '第一生产厂区', 1, 1),
('FA002', '二厂区', '第二生产厂区', 2, 1),
('FA003', '三厂区', '第三生产厂区', 3, 1),
('FA004', '办公区', '行政办公区域', 4, 1),
('FA005', '仓储区', '仓储物流区域', 5, 1);

-- =====================================================
-- 7. 创建隐患类型配置表
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_type`;
CREATE TABLE `t_hazard_type` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '类型ID',
    `type_code` VARCHAR(32) NOT NULL COMMENT '类型编码',
    `type_name` VARCHAR(64) NOT NULL COMMENT '类型名称',
    `description` VARCHAR(255) DEFAULT NULL COMMENT '描述',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0禁用 1启用)',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_type_code` (`type_code`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患类型配置表';

-- =====================================================
-- 8. 插入示例隐患类型数据
-- =====================================================
INSERT INTO `t_hazard_type` (`type_code`, `type_name`, `description`, `sort_order`, `status`) VALUES
('HT001', '设备安全', '设备设施安全隐患', 1, 1),
('HT002', '消防安全', '消防安全隐患', 2, 1),
('HT003', '作业安全', '作业操作安全隐患', 3, 1),
('HT004', '电气安全', '电气设备安全隐患', 4, 1),
('HT005', '化学品安全', '危险化学品安全隐患', 5, 1),
('HT006', '环境安全', '环境安全隐患', 6, 1),
('HT007', '职业健康', '职业健康安全隐患', 7, 1),
('HT008', '其他', '其他安全隐患', 8, 1);
