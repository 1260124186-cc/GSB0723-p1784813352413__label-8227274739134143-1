-- =====================================================
-- 停工窗口联动闭环 - 数据库扩展脚本
-- 说明:
--   1. 所有新增列均为可空或带默认值, 不影响原有非停工历史数据
--   2. shutdown_flag=0 的历史记录保持原有行为
--   3. 跟进记录独立成表 t_hazard_followup, 不污染 t_hazard 主表
--   4. 图片类型扩展: 3=整改前, 4=整改后 (保留 1=上报, 2=整改 兼容旧数据)
-- =====================================================

USE hazard_inspection;

-- =====================================================
-- 1. t_hazard 增加停工窗口相关字段
-- =====================================================
ALTER TABLE `t_hazard`
  ADD COLUMN `shutdown_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '是否停工窗口隐患(0否 1是)' AFTER `accept_time`,
  ADD COLUMN `window_no` VARCHAR(32) DEFAULT NULL COMMENT '停工窗口编号 JG-装置简称-YYYYMMDD-NN' AFTER `shutdown_flag`,
  ADD COLUMN `device_code` VARCHAR(16) DEFAULT NULL COMMENT '装置简称(YLQ1/YLQ2/FCT/GY)' AFTER `window_no`,
  ADD COLUMN `area_level` VARCHAR(8) DEFAULT NULL COMMENT '区域等级(甲/乙/丙)' AFTER `device_code`,
  ADD COLUMN `check_point` VARCHAR(128) DEFAULT NULL COMMENT '检查点位' AFTER `area_level`,
  ADD COLUMN `shutdown_category` VARCHAR(32) DEFAULT NULL COMMENT '停工隐患分类(HOT_WORK/TEMP_ELEC/BLIND_PLATE/CONFINED_SPACE)' AFTER `check_point`,
  ADD COLUMN `high_risk` TINYINT NOT NULL DEFAULT 0 COMMENT '是否高风险(0否 1是)' AFTER `shutdown_category`,
  ADD COLUMN `key_track` TINYINT NOT NULL DEFAULT 0 COMMENT '是否重点跟踪(0否 1是)' AFTER `high_risk`,
  ADD COLUMN `parent_hazard_id` BIGINT NOT NULL DEFAULT 0 COMMENT '主记录ID(0表示自身是主记录)' AFTER `key_track`,
  ADD COLUMN `merge_key` VARCHAR(128) DEFAULT NULL COMMENT '合并键=window_no+日期+装置+点位+分类' AFTER `parent_hazard_id`,
  ADD COLUMN `rectify_deadline` DATETIME DEFAULT NULL COMMENT '整改时限' AFTER `merge_key`,
  ADD COLUMN `manual_deadline` TINYINT NOT NULL DEFAULT 0 COMMENT '整改时限是否手工指定(0自动 1手工)' AFTER `rectify_deadline`,
  ADD COLUMN `is_overdue` TINYINT NOT NULL DEFAULT 0 COMMENT '是否逾期(0否 1是, 运行时刷新)' AFTER `manual_deadline`,
  ADD COLUMN `recheck_status` TINYINT NOT NULL DEFAULT 0 COMMENT '复核状态(0无需复核 1待复核 2复核通过 3复核不通过)' AFTER `is_overdue`,
  ADD COLUMN `recheck_user_id` BIGINT DEFAULT NULL COMMENT '复核人ID' AFTER `recheck_status`,
  ADD COLUMN `recheck_time` DATETIME DEFAULT NULL COMMENT '复核时间' AFTER `recheck_user_id`,
  ADD COLUMN `recheck_remark` VARCHAR(500) DEFAULT NULL COMMENT '复核备注/不通过原因' AFTER `recheck_time`,
  ADD COLUMN `recheck_fail_count` INT NOT NULL DEFAULT 0 COMMENT '48小时内复核不通过累计次数' AFTER `recheck_remark`,
  ADD COLUMN `last_recheck_fail_time` DATETIME DEFAULT NULL COMMENT '最近一次复核不通过时间' AFTER `recheck_fail_count`,
  ADD COLUMN `review_fail_count` INT NOT NULL DEFAULT 0 COMMENT '停工复查连续不通过次数(盲板/受限空间升级高风险用)' AFTER `last_recheck_fail_time`,
  ADD KEY `idx_window_no` (`window_no`),
  ADD KEY `idx_merge_key` (`merge_key`),
  ADD KEY `idx_parent_hazard_id` (`parent_hazard_id`),
  ADD KEY `idx_key_track` (`key_track`),
  ADD KEY `idx_high_risk` (`high_risk`),
  ADD KEY `idx_rectify_deadline` (`rectify_deadline`),
  ADD KEY `idx_shutdown_flag` (`shutdown_flag`);

-- =====================================================
-- 2. 跟进记录表 (停工窗口合并后的跟进补充上报)
--    不写入 t_hazard 主表, 避免统计串号
-- =====================================================
CREATE TABLE IF NOT EXISTS `t_hazard_followup` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '跟进ID',
  `hazard_id` BIGINT NOT NULL COMMENT '主隐患ID(主记录)',
  `window_no` VARCHAR(32) DEFAULT NULL COMMENT '停工窗口编号(冗余便于查询)',
  `reporter_id` BIGINT NOT NULL COMMENT '跟进上报人ID',
  `report_time` DATETIME NOT NULL COMMENT '跟进上报时间',
  `supplement_desc` VARCHAR(1000) DEFAULT NULL COMMENT '补充描述',
  `image_urls` TEXT DEFAULT NULL COMMENT '现场照片JSON数组',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_hazard_id` (`hazard_id`),
  KEY `idx_window_no` (`window_no`),
  KEY `idx_report_time` (`report_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='停工窗口隐患跟进记录表';

-- =====================================================
-- 3. 隐患图片类型扩展
--    type 1=上报图片 2=整改图片(旧) 3=整改前图片 4=整改后图片
-- =====================================================
-- (无需DDL变更, t_hazard_image.type 为 TINYINT, 直接写入新值即可)

-- =====================================================
-- 4. 操作日志动作扩展
--    新增 recheck(复核) / followup(跟进合并) 动作, 复用 t_hazard_log.action 字段
-- =====================================================
