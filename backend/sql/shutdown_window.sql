-- =====================================================
-- 停工窗口联动闭环 - 数据库扩展脚本
-- 适用于 7月底乙烯裂解装置停工检修场景
-- 说明：全部为新增表 + 新增可空列，不改动已有数据。
--       历史/日常隐患通过 shutdown_window_id IS NULL 天然区分，
--       本脚本不做任何 UPDATE 迁移，保证已关闭历史数据不被误迁。
-- 执行方式: mysql -u root -p hazard_inspection < shutdown_window.sql
-- =====================================================

USE hazard_inspection;

-- =====================================================
-- 1. 停工窗口表
-- =====================================================
DROP TABLE IF EXISTS `t_shutdown_window`;
CREATE TABLE `t_shutdown_window` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '窗口ID',
    `window_no` VARCHAR(32) NOT NULL COMMENT '窗口编号(JG-装置简称-YYYYMMDD-两位流水号)',
    `device_code` VARCHAR(16) NOT NULL COMMENT '装置简称(YLQ1/YLQ2/FCT/GY)',
    `device_name` VARCHAR(64) DEFAULT NULL COMMENT '装置名称',
    `start_time` DATETIME DEFAULT NULL COMMENT '停工开始时间',
    `end_time` DATETIME DEFAULT NULL COMMENT '停工结束时间',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '状态(0未开始 1进行中 2已结束)',
    `description` VARCHAR(255) DEFAULT NULL COMMENT '描述',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_window_no` (`window_no`),
    KEY `idx_device_code` (`device_code`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='停工窗口表';

-- =====================================================
-- 2. 扩展隐患表 t_hazard - 停工窗口相关字段(全部可空)
-- 说明：不使用 AFTER 定位，避免依赖 extend_schema.sql 的列顺序
-- =====================================================
ALTER TABLE `t_hazard`
ADD COLUMN `shutdown_window_id` BIGINT DEFAULT NULL COMMENT '关联停工窗口ID(NULL=日常隐患)',
ADD COLUMN `window_no` VARCHAR(32) DEFAULT NULL COMMENT '停工窗口编号(冗余)',
ADD COLUMN `area_level` TINYINT DEFAULT NULL COMMENT '区域等级(1甲类 2乙类 3丙类 4公用工程)',
ADD COLUMN `check_point` VARCHAR(128) DEFAULT NULL COMMENT '检查点位',
ADD COLUMN `shutdown_category` TINYINT DEFAULT NULL COMMENT '停工隐患分类(1动火隔离 2临时用电 3盲板标识 4受限空间监护)',
ADD COLUMN `risk_level` TINYINT DEFAULT 0 COMMENT '风险等级(0普通 1高风险)',
ADD COLUMN `is_follow` TINYINT DEFAULT 0 COMMENT '记录类型(0主记录 1跟进记录)',
ADD COLUMN `parent_id` BIGINT DEFAULT NULL COMMENT '跟进记录指向的主记录ID',
ADD COLUMN `key_track` TINYINT DEFAULT 0 COMMENT '重点跟踪(0否 1是)',
ADD COLUMN `deadline_time` DATETIME DEFAULT NULL COMMENT '整改时限',
ADD COLUMN `overdue_flag` TINYINT DEFAULT 0 COMMENT '逾期标记(0未逾期 1已逾期)',
ADD COLUMN `recheck_fail_count` INT DEFAULT 0 COMMENT '复核不通过累计次数',
ADD INDEX `idx_shutdown_window_id` (`shutdown_window_id`),
ADD INDEX `idx_parent_id` (`parent_id`),
ADD INDEX `idx_is_follow` (`is_follow`),
ADD INDEX `idx_key_track` (`key_track`);

-- =====================================================
-- 3. 复核记录表(高风险停工隐患整改后的复核，替代复查)
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_recheck`;
CREATE TABLE `t_hazard_recheck` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    `hazard_id` BIGINT NOT NULL COMMENT '隐患ID',
    `recheck_result` TINYINT NOT NULL COMMENT '复核结果(0不通过 1通过)',
    `reason` VARCHAR(500) DEFAULT NULL COMMENT '不通过原因/备注',
    `rechecker_id` BIGINT NOT NULL COMMENT '复核人ID',
    `rechecker_name` VARCHAR(64) DEFAULT NULL COMMENT '复核人姓名',
    `recheck_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '复核时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_hazard_id` (`hazard_id`),
    KEY `idx_rechecker_id` (`rechecker_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患复核记录表';

-- =====================================================
-- 4. 扩展隐患编号序列表 date_key 长度
-- 停工窗口复用该表生成流水号，序列key形如 SW-YLQ1-YYYYMMDD，超过原 VARCHAR(8)
-- =====================================================
ALTER TABLE `t_hazard_sequence` MODIFY COLUMN `date_key` VARCHAR(32) NOT NULL COMMENT '序列键(日常:yyyyMMdd 停工:SW-装置-yyyyMMdd)';

SELECT '停工窗口扩展脚本执行完成!' AS message;
