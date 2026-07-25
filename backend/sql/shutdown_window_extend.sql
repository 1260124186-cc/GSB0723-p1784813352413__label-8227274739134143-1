-- =====================================================
-- 停工窗口联动闭环功能 - 数据库扩展脚本
-- 基于现有隐患排查系统扩展，不影响原有数据
-- =====================================================

USE hazard_inspection;

-- =====================================================
-- 1. 停工窗口表
-- =====================================================
DROP TABLE IF EXISTS `t_shutdown_window`;
CREATE TABLE `t_shutdown_window` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '窗口ID',
    `window_no` VARCHAR(64) NOT NULL COMMENT '窗口编号(JG-装置简称-YYYYMMDD-两位流水号)',
    `device_code` VARCHAR(16) NOT NULL COMMENT '装置简称(YLQ1/YLQ2/FCT/GY)',
    `device_name` VARCHAR(64) NOT NULL COMMENT '装置名称',
    `start_time` DATETIME NOT NULL COMMENT '停工开始时间',
    `end_time` DATETIME DEFAULT NULL COMMENT '停工结束时间',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(0已关闭 1进行中)',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '窗口说明',
    `create_by` BIGINT DEFAULT NULL COMMENT '创建人ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_window_no` (`window_no`),
    KEY `idx_device_code` (`device_code`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='停工窗口表';

-- =====================================================
-- 2. 扩展 t_hazard 表 - 增加停工窗口相关字段
-- =====================================================
ALTER TABLE `t_hazard`
    ADD COLUMN `record_type` TINYINT NOT NULL DEFAULT 0 COMMENT '记录类型(0普通隐患 1停工主记录 2停工跟进记录)' AFTER `hazard_no`,
    ADD COLUMN `shutdown_window_id` BIGINT DEFAULT NULL COMMENT '关联停工窗口ID' AFTER `record_type`,
    ADD COLUMN `window_no` VARCHAR(64) DEFAULT NULL COMMENT '停工窗口编号(冗余)' AFTER `shutdown_window_id`,
    ADD COLUMN `device_code` VARCHAR(16) DEFAULT NULL COMMENT '装置简称' AFTER `window_no`,
    ADD COLUMN `check_point` VARCHAR(128) DEFAULT NULL COMMENT '检查点位' AFTER `device_code`,
    ADD COLUMN `area_level` TINYINT DEFAULT NULL COMMENT '区域等级(1甲类 2乙类 3丙类 4公用工程)' AFTER `check_point`,
    ADD COLUMN `shutdown_category` TINYINT DEFAULT NULL COMMENT '停工隐患分类(1动火隔离不到位 2临时用电不规范 3盲板抽堵标识不一致 4受限空间监护缺失)' AFTER `area_level`,
    ADD COLUMN `is_high_risk` TINYINT NOT NULL DEFAULT 0 COMMENT '是否高风险(0否 1是)' AFTER `shutdown_category`,
    ADD COLUMN `is_focus_track` TINYINT NOT NULL DEFAULT 0 COMMENT '是否重点跟踪(0否 1是)' AFTER `is_high_risk`,
    ADD COLUMN `parent_hazard_id` BIGINT DEFAULT NULL COMMENT '主记录ID(跟进记录关联主记录)' AFTER `is_focus_track`,
    ADD COLUMN `deadline` DATETIME DEFAULT NULL COMMENT '整改截止时间' AFTER `parent_hazard_id`,
    ADD COLUMN `is_overdue` TINYINT NOT NULL DEFAULT 0 COMMENT '是否逾期(0否 1是)' AFTER `deadline`,
    ADD COLUMN `review_fail_count` INT NOT NULL DEFAULT 0 COMMENT '连续复查不通过次数' AFTER `is_overdue`,
    ADD COLUMN `recheck_result` TINYINT DEFAULT NULL COMMENT '最近复核结果(0不通过 1通过)' AFTER `review_fail_count`,
    ADD COLUMN `recheck_remark` VARCHAR(500) DEFAULT NULL COMMENT '最近复核备注' AFTER `recheck_result`,
    ADD COLUMN `recheck_user_id` BIGINT DEFAULT NULL COMMENT '最近复核人ID' AFTER `recheck_remark`,
    ADD COLUMN `recheck_time` DATETIME DEFAULT NULL COMMENT '最近复核时间' AFTER `recheck_user_id`,
    ADD COLUMN `recheck_fail_count` INT NOT NULL DEFAULT 0 COMMENT '48小时内复核不通过次数' AFTER `recheck_time`,
    ADD COLUMN `last_recheck_fail_time` DATETIME DEFAULT NULL COMMENT '最近一次复核不通过时间' AFTER `recheck_fail_count`,
    ADD KEY `idx_record_type` (`record_type`),
    ADD KEY `idx_shutdown_window_id` (`shutdown_window_id`),
    ADD KEY `idx_window_no` (`window_no`),
    ADD KEY `idx_parent_hazard_id` (`parent_hazard_id`),
    ADD KEY `idx_is_high_risk` (`is_high_risk`),
    ADD KEY `idx_is_focus_track` (`is_focus_track`),
    ADD KEY `idx_is_overdue` (`is_overdue`),
    ADD KEY `idx_deadline` (`deadline`);

-- =====================================================
-- 3. 隐患跟进记录表 (位置合并后挂到主记录下的跟进上报)
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_follow_up`;
CREATE TABLE `t_hazard_follow_up` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '跟进记录ID',
    `main_hazard_id` BIGINT NOT NULL COMMENT '主隐患记录ID',
    `reporter_id` BIGINT NOT NULL COMMENT '跟进上报人ID',
    `reporter_name` VARCHAR(64) DEFAULT NULL COMMENT '跟进上报人姓名(冗余)',
    `report_time` DATETIME NOT NULL COMMENT '跟进上报时间',
    `supplementary_desc` VARCHAR(500) DEFAULT NULL COMMENT '补充描述',
    `image_urls` TEXT DEFAULT NULL COMMENT '现场照片URL列表(JSON数组)',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_main_hazard_id` (`main_hazard_id`),
    KEY `idx_reporter_id` (`reporter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患跟进记录表(停工窗口位置合并)';

-- =====================================================
-- 4. 复核记录表 (高风险问题整改后的复核环节)
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_recheck`;
CREATE TABLE `t_hazard_recheck` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '复核记录ID',
    `hazard_id` BIGINT NOT NULL COMMENT '隐患ID',
    `recheck_result` TINYINT NOT NULL COMMENT '复核结果(0不通过 1通过)',
    `recheck_remark` VARCHAR(500) DEFAULT NULL COMMENT '复核备注(不通过时必填原因)',
    `recheck_user_id` BIGINT NOT NULL COMMENT '复核人ID',
    `recheck_user_name` VARCHAR(64) DEFAULT NULL COMMENT '复核人姓名(冗余)',
    `recheck_time` DATETIME NOT NULL COMMENT '复核时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_hazard_id` (`hazard_id`),
    KEY `idx_recheck_time` (`recheck_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='复核记录表(高风险隐患)';

-- =====================================================
-- 5. 扩展 t_hazard_image 表 - 支持整改前后对比图片
-- =====================================================
ALTER TABLE `t_hazard_image`
    ADD COLUMN `image_category` TINYINT NOT NULL DEFAULT 0 COMMENT '图片分类(0默认 1上报图片 2整改图片(通用) 3整改前对比图片 4整改后对比图片)' AFTER `type`;

-- 更新现有数据的image_category
UPDATE `t_hazard_image` SET `image_category` = 1 WHERE `type` = 1;
UPDATE `t_hazard_image` SET `image_category` = 2 WHERE `type` = 2;

-- =====================================================
-- 6. 扩展隐患状态 - 在Constants中增加状态7: 待复核
-- 这里不需要数据库变更，但需要在代码中添加
-- 状态7: 待复核 (高风险停工隐患整改后)
--
-- 整改截止时间规则(代码逻辑, Constants.AreaLevel):
--   甲类区域: 4小时
--   乙类区域: 8小时
--   丙类区域: 24小时
--   公用工程: 24小时 (白班06:00-22:00上报)
--              次日10:00 (夜班22:00-06:00上报)
-- =====================================================

-- =====================================================
-- 6.5 扩展 t_hazard_log 表 - 增加user_name冗余字段
-- =====================================================
ALTER TABLE `t_hazard_log`
    ADD COLUMN `user_name` VARCHAR(64) DEFAULT NULL COMMENT '操作用户姓名(冗余)' AFTER `user_id`;

-- =====================================================
-- 7. 插入示例停工窗口数据
-- =====================================================
INSERT INTO `t_shutdown_window` (`window_no`, `device_code`, `device_name`, `start_time`, `status`, `description`) VALUES
('JG-YLQ1-20260728-01', 'YLQ1', '乙烯裂解一区', '2026-07-28 08:00:00', 1, '7月底乙烯裂解一区72小时停工检修');

-- =====================================================
-- 8. 隐患合并请求表（待合并判断 - 值班长确认）
-- =====================================================
DROP TABLE IF EXISTS `t_hazard_merge_request`;
CREATE TABLE `t_hazard_merge_request` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '合并请求ID',
    `new_hazard_id` BIGINT NOT NULL COMMENT '新上报的隐患ID',
    `target_main_hazard_id` BIGINT NOT NULL COMMENT '目标主记录ID',
    `window_no` VARCHAR(64) DEFAULT NULL COMMENT '窗口编号',
    `device_code` VARCHAR(16) DEFAULT NULL COMMENT '装置代码',
    `check_point` VARCHAR(128) DEFAULT NULL COMMENT '检查点位',
    `shutdown_category` TINYINT DEFAULT NULL COMMENT '停工隐患分类',
    `report_date` VARCHAR(16) DEFAULT NULL COMMENT '上报日期(yyyy-MM-dd)',
    `reporter_id` BIGINT DEFAULT NULL COMMENT '上报人ID',
    `reporter_name` VARCHAR(64) DEFAULT NULL COMMENT '上报人姓名(冗余)',
    `new_description` VARCHAR(500) DEFAULT NULL COMMENT '新上报隐患描述',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '状态(0待判断 1已并入 2已拒绝/新开)',
    `handler_id` BIGINT DEFAULT NULL COMMENT '处理人ID(值班长)',
    `handler_name` VARCHAR(64) DEFAULT NULL COMMENT '处理人姓名',
    `conclusion` VARCHAR(500) DEFAULT NULL COMMENT '处理结论/意见',
    `handle_time` DATETIME DEFAULT NULL COMMENT '处理时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_new_hazard_id` (`new_hazard_id`),
    KEY `idx_target_main_hazard_id` (`target_main_hazard_id`),
    KEY `idx_status` (`status`),
    KEY `idx_window_no` (`window_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='隐患合并请求表(待合并判断)';
