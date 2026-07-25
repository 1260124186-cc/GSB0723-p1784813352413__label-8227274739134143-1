-- =====================================================
-- 隐患排查系统 - 测试数据
-- 用于功能验证和演示
-- =====================================================

-- 使用数据库
USE hazard_inspection;

-- ==================== 清理测试数据 ====================
-- 注意：生产环境请勿执行此部分

-- 删除操作日志
DELETE FROM t_operation_log WHERE 1=1;

-- 删除隐患操作日志
DELETE FROM t_hazard_log WHERE 1=1;

-- 删除隐患法规关联
DELETE FROM t_hazard_regulation WHERE 1=1;

-- 删除隐患图片
DELETE FROM t_hazard_image WHERE 1=1;

-- 删除隐患序列
DELETE FROM t_hazard_sequence WHERE 1=1;

-- 删除隐患
DELETE FROM t_hazard WHERE 1=1;

-- 删除订阅消息
DELETE FROM t_subscribe_message WHERE 1=1;

-- 删除测试用户（保留管理员）
DELETE FROM t_user WHERE 1=1;

-- ==================== 插入测试用户 ====================
-- 5个层级的测试用户，每级2人

-- 1级用户（一线员工）
INSERT INTO t_user (openid, nickname, avatar, phone, level, status, create_time) VALUES
('test_openid_101', '张伟', '', '13800000101', 1, 1, NOW()),
('test_openid_102', '李娜', '', '13800000102', 1, 1, NOW());

-- 2级用户（班组长）
INSERT INTO t_user (openid, nickname, avatar, phone, level, status, create_time) VALUES
('test_openid_201', '王强', '', '13800000201', 2, 1, NOW()),
('test_openid_202', '刘芳', '', '13800000202', 2, 1, NOW());

-- 3级用户（车间主任）
INSERT INTO t_user (openid, nickname, avatar, phone, level, status, create_time) VALUES
('test_openid_301', '陈明', '', '13800000301', 3, 1, NOW()),
('test_openid_302', '杨静', '', '13800000302', 3, 1, NOW());

-- 4级用户（安全主管）
INSERT INTO t_user (openid, nickname, avatar, phone, level, status, create_time) VALUES
('test_openid_401', '赵勇', '', '13800000401', 4, 1, NOW()),
('test_openid_402', '周敏', '', '13800000402', 4, 1, NOW());

-- 5级用户（厂长/经理）
INSERT INTO t_user (openid, nickname, avatar, phone, level, status, create_time) VALUES
('test_openid_501', '吴总', '', '13800000501', 5, 1, NOW()),
('test_openid_502', '孙总', '', '13800000502', 5, 1, NOW());

-- ==================== 插入测试法规 ====================

INSERT INTO t_regulation (code, title, content, category, status, create_time) VALUES
('GB2894-2008', '安全标志及其使用导则', '规定了安全标志的分类、设计和使用要求，适用于工矿企业、交通运输等场所的安全标志设置。', '安全标志', 1, NOW()),
('GB50016-2014', '建筑设计防火规范', '规定了建筑设计中的防火要求，包括防火分区、安全疏散、消防设施等方面的规定。', '消防安全', 1, NOW()),
('GB50140-2005', '建筑灭火器配置设计规范', '规定了建筑灭火器的配置要求，包括灭火器类型选择、配置数量和位置等。', '消防安全', 1, NOW()),
('AQ3009-2007', '危险场所电气防爆安全规范', '规定了爆炸危险场所电气设备的选型、安装、维护等安全要求。', '电气安全', 1, NOW()),
('GB30871-2014', '化学品生产单位特殊作业安全规范', '规定了化学品生产单位进行动火、进入受限空间等特殊作业的安全要求。', '作业安全', 1, NOW()),
('GB/T11651-2008', '个体防护装备选用规范', '规定了个体防护装备的分类、选用原则和使用维护要求。', '劳动防护', 1, NOW()),
('AQ3013-2008', '危险化学品仓储场所安全评价导则', '规定了危险化学品仓储场所的安全评价方法和要求。', '储存安全', 1, NOW()),
('GB50160-2008', '石油化工企业设计防火规范', '规定了石油化工企业的防火设计要求，包括总平面布置、工艺装置等。', '石化安全', 1, NOW()),
('GBZ1-2010', '工业企业设计卫生标准', '规定了工业企业工作场所的卫生要求，包括有害因素控制、卫生设施等。', '职业卫生', 1, NOW()),
('GB18218-2018', '危险化学品重大危险源辨识', '规定了危险化学品重大危险源的辨识方法和标准。', '危化品安全', 1, NOW());

-- ==================== 插入测试隐患 ====================

-- 获取用户ID（假设自增ID从1开始）
SET @user1 = 1;  -- 张伟
SET @user2 = 2;  -- 李娜
SET @user3 = 3;  -- 王强
SET @user4 = 4;  -- 刘芳
SET @user5 = 5;  -- 陈明
SET @user6 = 7;  -- 赵勇
SET @user7 = 9;  -- 吴总

-- 隐患1：待处理状态（刚上报）
INSERT INTO t_hazard (hazard_no, reporter_id, description, ai_analysis, status, current_level, create_time, update_time) VALUES
('HD202402040001', @user1, '车间东侧消防通道被杂物堵塞，影响紧急疏散', 
'{"hasHazard":true,"description":"消防通道被堵塞，存在安全隐患","severity":"high","regulations":[{"code":"GB50016-2014","title":"建筑设计防火规范","violation":"违反疏散通道畅通要求"}],"suggestions":["立即清理通道杂物","设置禁止堆放标识"]}',
0, 1, NOW(), NOW());

-- 隐患2：已推送状态（推送到2级）
INSERT INTO t_hazard (hazard_no, reporter_id, description, ai_analysis, status, current_level, create_time, update_time) VALUES
('HD202402040002', @user2, '化学品储存区未张贴危险警示标识', 
'{"hasHazard":true,"description":"危险区域缺少警示标识","severity":"medium","regulations":[{"code":"GB2894-2008","title":"安全标志及其使用导则","violation":"缺少必要的警示标识"}],"suggestions":["张贴危险化学品警示标识","设置禁止吸烟标识"]}',
1, 2, DATE_SUB(NOW(), INTERVAL 1 DAY), NOW());

-- 隐患3：整改中状态
INSERT INTO t_hazard (hazard_no, reporter_id, description, ai_analysis, status, current_level, assignee_id, create_time, update_time) VALUES
('HD202402040003', @user1, '配电室灭火器已过期，需要更换', 
'{"hasHazard":true,"description":"灭火器过期失效","severity":"high","regulations":[{"code":"GB50140-2005","title":"建筑灭火器配置设计规范","violation":"灭火器未按期检修更换"}],"suggestions":["立即更换过期灭火器","建立灭火器定期检查制度"]}',
2, 2, @user2, DATE_SUB(NOW(), INTERVAL 2 DAY), NOW());

-- 隐患4：待复查状态
INSERT INTO t_hazard (hazard_no, reporter_id, description, ai_analysis, status, current_level, assignee_id, rectify_desc, rectify_time, rectify_user_id, create_time, update_time) VALUES
('HD202402040004', @user2, '员工未佩戴安全帽进入生产区域', 
'{"hasHazard":true,"description":"员工未佩戴个人防护装备","severity":"medium","regulations":[{"code":"GB/T11651-2008","title":"个体防护装备选用规范","violation":"未按要求佩戴安全帽"}],"suggestions":["加强安全培训","设置进入提醒标识"]}',
3, 3, @user3, '已对相关员工进行安全培训，并在入口处设置安全帽佩戴提醒标识', DATE_SUB(NOW(), INTERVAL 1 HOUR), @user3, DATE_SUB(NOW(), INTERVAL 3 DAY), NOW());

-- 隐患5：待验收状态
INSERT INTO t_hazard (hazard_no, reporter_id, description, ai_analysis, status, current_level, assignee_id, rectify_desc, rectify_time, rectify_user_id, review_user_id, review_time, create_time, update_time) VALUES
('HD202402040005', @user1, '易燃物品堆放不规范，存在火灾隐患', 
'{"hasHazard":true,"description":"易燃物品存储不当","severity":"high","regulations":[{"code":"AQ3013-2008","title":"危险化学品仓储场所安全评价导则","violation":"易燃物品未按规定存储"}],"suggestions":["重新规范存放位置","保持安全间距"]}',
4, 4, @user4, '已将易燃物品移至专用储存区，按照规范要求进行分类存放', DATE_SUB(NOW(), INTERVAL 2 HOUR), @user4, @user5, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_SUB(NOW(), INTERVAL 4 DAY), NOW());

-- 隐患6：已闭环状态
INSERT INTO t_hazard (hazard_no, reporter_id, description, ai_analysis, status, current_level, assignee_id, rectify_desc, rectify_time, rectify_user_id, review_user_id, review_time, accept_user_id, accept_time, create_time, update_time) VALUES
('HD202402040006', @user2, '电气线路老化，存在漏电风险', 
'{"hasHazard":true,"description":"电气线路老化隐患","severity":"high","regulations":[{"code":"AQ3009-2007","title":"危险场所电气防爆安全规范","violation":"电气设备维护不当"}],"suggestions":["更换老化线路","加装漏电保护装置"]}',
5, 5, @user3, '已更换全部老化线路，并加装漏电保护装置，经电工检测合格', DATE_SUB(NOW(), INTERVAL 1 DAY), @user3, @user5, DATE_SUB(NOW(), INTERVAL 12 HOUR), @user7, DATE_SUB(NOW(), INTERVAL 6 HOUR), DATE_SUB(NOW(), INTERVAL 5 DAY), NOW());

-- ==================== 插入隐患图片 ====================

-- 隐患1的图片
INSERT INTO t_hazard_image (hazard_id, image_url, type, create_time) VALUES
(1, '/uploads/test/hazard1_1.jpg', 1, NOW()),
(1, '/uploads/test/hazard1_2.jpg', 1, NOW());

-- 隐患3的图片（上报+整改）
INSERT INTO t_hazard_image (hazard_id, image_url, type, create_time) VALUES
(3, '/uploads/test/hazard3_1.jpg', 1, NOW()),
(3, '/uploads/test/hazard3_rectify.jpg', 2, NOW());

-- 隐患6的图片（上报+整改）
INSERT INTO t_hazard_image (hazard_id, image_url, type, create_time) VALUES
(6, '/uploads/test/hazard6_1.jpg', 1, NOW()),
(6, '/uploads/test/hazard6_rectify1.jpg', 2, NOW()),
(6, '/uploads/test/hazard6_rectify2.jpg', 2, NOW());

-- ==================== 插入隐患法规关联 ====================

INSERT INTO t_hazard_regulation (hazard_id, regulation_id) VALUES
(1, 2),  -- 隐患1 关联 GB50016-2014
(2, 1),  -- 隐患2 关联 GB2894-2008
(3, 3),  -- 隐患3 关联 GB50140-2005
(4, 6),  -- 隐患4 关联 GB/T11651-2008
(5, 7),  -- 隐患5 关联 AQ3013-2008
(6, 4);  -- 隐患6 关联 AQ3009-2007

-- ==================== 插入隐患操作日志 ====================

-- 隐患1的日志
INSERT INTO t_hazard_log (hazard_id, user_id, action, content, create_time) VALUES
(1, @user1, 'create', '上报隐患: 车间东侧消防通道被杂物堵塞', NOW());

-- 隐患2的日志
INSERT INTO t_hazard_log (hazard_id, user_id, action, content, create_time) VALUES
(2, @user2, 'create', '上报隐患: 化学品储存区未张贴危险警示标识', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, @user2, 'push', '从1级推送到2级', DATE_SUB(NOW(), INTERVAL 23 HOUR));

-- 隐患3的日志
INSERT INTO t_hazard_log (hazard_id, user_id, action, content, create_time) VALUES
(3, @user1, 'create', '上报隐患: 配电室灭火器已过期', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(3, @user1, 'push', '从1级推送到2级', DATE_SUB(NOW(), INTERVAL 47 HOUR)),
(3, @user3, 'assign', '指派2级用户[李娜]进行整改', DATE_SUB(NOW(), INTERVAL 46 HOUR));

-- 隐患6的日志（完整流程）
INSERT INTO t_hazard_log (hazard_id, user_id, action, content, create_time) VALUES
(6, @user2, 'create', '上报隐患: 电气线路老化', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(6, @user2, 'push', '从1级推送到2级', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(6, @user3, 'push', '从2级推送到3级', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(6, @user5, 'assign', '指派2级用户[王强]进行整改', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(6, @user3, 'rectify', '提交整改: 已更换全部老化线路', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(6, @user5, 'review', '复查通过', DATE_SUB(NOW(), INTERVAL 12 HOUR)),
(6, @user7, 'accept', '验收通过，隐患闭环', DATE_SUB(NOW(), INTERVAL 6 HOUR));

-- ==================== 更新序列号 ====================

INSERT INTO t_hazard_sequence (date_str, seq_no) VALUES
(DATE_FORMAT(NOW(), '%Y%m%d'), 6);

-- ==================== 验证数据 ====================

SELECT '测试数据插入完成' AS message;

SELECT '用户统计' AS title, COUNT(*) AS count FROM t_user;
SELECT '法规统计' AS title, COUNT(*) AS count FROM t_regulation;
SELECT '隐患统计' AS title, COUNT(*) AS count FROM t_hazard;
SELECT '各状态隐患数量' AS title, status, COUNT(*) AS count FROM t_hazard GROUP BY status;
