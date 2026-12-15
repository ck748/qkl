-- ============================================================================
-- 缺陷检测系统（defectDetection）数据库部署脚本
-- 生成日期：2026-12-15
-- 结构来源：本机 MySQL 8.0.40 defect_detection 库真实结构，并按代码实体校对
-- 用法：mysql -uroot -p < deploy.sql
-- 说明：脚本可重复执行，同名表会被重建（会清空该表数据）
-- ============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `defect_detection`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;
USE `defect_detection`;

-- ============================================================================
-- 一、业务表结构（13 张）
-- ============================================================================

DROP TABLE IF EXISTS `annotation_data`;
CREATE TABLE `annotation_data` (
  `id` int NOT NULL AUTO_INCREMENT,
  `raw_image_id` int NOT NULL,
  `task_id` int DEFAULT NULL,
  `category` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `category_id` tinyint DEFAULT NULL,
  `x` decimal(10,4) NOT NULL,
  `y` decimal(10,4) NOT NULL,
  `width` decimal(10,4) NOT NULL,
  `height` decimal(10,4) NOT NULL,
  `confidence` decimal(6,3) DEFAULT '1.000',
  `is_difficult` tinyint DEFAULT '0',
  `annotator_id` int DEFAULT NULL,
  `annotator_name` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `annotation_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `is_verified` tinyint DEFAULT '0',
  `verifier_id` int DEFAULT NULL,
  `verify_time` datetime DEFAULT NULL,
  `is_deleted` tinyint DEFAULT '0',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_raw_image` (`raw_image_id`) USING BTREE,
  KEY `idx_task` (`task_id`) USING BTREE,
  KEY `idx_category` (`category_id`) USING BTREE,
  CONSTRAINT `annotation_data_ibfk_1` FOREIGN KEY (`raw_image_id`) REFERENCES `raw_image` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `api`;
CREATE TABLE `api` (
  `id` int NOT NULL AUTO_INCREMENT,
  `is_deleted` decimal(1,0) DEFAULT '0',
  `create_time` datetime DEFAULT NULL,
  `create_id` int DEFAULT NULL,
  `create_name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `update_id` int DEFAULT NULL,
  `validity_period` int DEFAULT '-1',
  `validity_times` int DEFAULT '-1',
  `permission_level` tinyint DEFAULT '0',
  `api_key` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `status` decimal(1,0) DEFAULT '1',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `counts` int DEFAULT '0',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `api_key` (`api_key`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;

-- 工业相机自动抓拍上传与 AI 检测记录
DROP TABLE IF EXISTS `camera_watch_record`;
CREATE TABLE `camera_watch_record` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `file_name` varchar(255) NOT NULL COMMENT '相机原始文件名',
  `stored_name` varchar(255) NOT NULL COMMENT '服务器存储文件名',
  `file_path` varchar(500) NOT NULL COMMENT '服务器物理存储路径',
  `web_url` varchar(500) DEFAULT NULL COMMENT 'Web访问路径',
  `file_size` varchar(64) DEFAULT NULL COMMENT '格式化文件大小',
  `file_bytes` bigint DEFAULT NULL COMMENT '文件字节大小',
  `upload_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '上传/捕获时间',
  `server_watch_dir` varchar(500) DEFAULT NULL COMMENT '服务器端存储目录',
  `status` varchar(32) DEFAULT '已上传' COMMENT '处理状态：已上传/检测中/已检测/检测失败',
  `annotated_name` varchar(255) DEFAULT NULL COMMENT 'AI带框结果图文件名',
  `ai_status` varchar(100) DEFAULT NULL COMMENT 'AI判定状态',
  `confidence` double DEFAULT NULL COMMENT 'AI置信度',
  `is_qualified` tinyint DEFAULT NULL COMMENT '是否合格(1合格 0不合格)',
  `defect_count` int DEFAULT '0' COMMENT '缺陷数量',
  `defections_json` text COMMENT '缺陷明细JSON',
  `detect_time` datetime DEFAULT NULL COMMENT 'AI检测完成时间',
  `is_deleted` tinyint DEFAULT '0' COMMENT '逻辑删除(0正常 1已删除)',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_detect_time` (`detect_time`) USING BTREE,
  KEY `idx_status` (`status`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC COMMENT='工业相机抓拍与AI检测记录表';

DROP TABLE IF EXISTS `defection`;
CREATE TABLE `defection` (
  `id` int NOT NULL AUTO_INCREMENT,
  `l` decimal(10,4) DEFAULT NULL,
  `h` decimal(10,4) DEFAULT NULL,
  `x` decimal(10,4) DEFAULT NULL,
  `y` decimal(10,4) DEFAULT NULL,
  `score` decimal(6,3) DEFAULT NULL,
  `detect_id` int DEFAULT NULL,
  `category` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `category_id` tinyint DEFAULT NULL,
  `severity_level` int DEFAULT NULL,
  `repair_suggestion` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `data_source` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT 'detection',
  `annotation_id` int DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `defection_category`;
CREATE TABLE `defection_category` (
  `id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `count` int DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `detect_log`;
CREATE TABLE `detect_log` (
  `id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `defections_sum` tinyint DEFAULT '0',
  `time` datetime DEFAULT NULL,
  `work_order_id` int DEFAULT NULL,
  `storage_path` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `data_source` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT 'detection',
  `raw_image_id` int DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `name` (`name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `device`;
CREATE TABLE `device` (
  `id` smallint NOT NULL AUTO_INCREMENT,
  `type` tinyint NOT NULL,
  `mac` char(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `ip` char(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `is_deleted` decimal(1,0) DEFAULT '0',
  `create_time` datetime DEFAULT NULL,
  `create_id` int DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `update_id` int DEFAULT NULL,
  `is_Connect` tinyint(1) DEFAULT '0',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `manager`;
CREATE TABLE `manager` (
  `id` smallint NOT NULL AUTO_INCREMENT,
  `account` varchar(11) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `password` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `phone_number` char(11) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `is_Online` tinyint(1) DEFAULT '0',
  `warnings_open` tinyint(1) DEFAULT '0',
  `warnings_level` tinyint DEFAULT '0',
  `phone_Way` tinyint(1) DEFAULT '0',
  `email_way` tinyint(1) DEFAULT '0',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `account` (`account`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `model`;
CREATE TABLE `model` (
  `id` smallint NOT NULL AUTO_INCREMENT,
  `name` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `param_storage_path` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `is_deleted` decimal(1,0) DEFAULT '0',
  `create_time` datetime DEFAULT NULL,
  `create_id` int DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `update_id` int DEFAULT NULL,
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `operator`;
CREATE TABLE `operator` (
  `id` smallint NOT NULL AUTO_INCREMENT,
  `job_id` int DEFAULT NULL,
  `login_pwd` char(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `op_pwd` char(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `is_deleted` decimal(1,0) DEFAULT '0',
  `create_time` datetime DEFAULT NULL,
  `create_id` int DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `update_id` int DEFAULT NULL,
  `create_name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `work_order_id` smallint DEFAULT NULL,
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `job_id` (`job_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `raw_image`;
CREATE TABLE `raw_image` (
  `id` int NOT NULL AUTO_INCREMENT,
  `image_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `image_path` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `image_size` bigint DEFAULT NULL,
  `image_width` int DEFAULT NULL,
  `image_height` int DEFAULT NULL,
  `upload_source` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT 'camera',
  `device_id` smallint DEFAULT NULL,
  `work_order_id` int DEFAULT NULL,
  `upload_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `upload_user_id` int DEFAULT NULL,
  `upload_user_name` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `status` tinyint DEFAULT '0',
  `is_deleted` tinyint DEFAULT '0',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_status` (`status`) USING BTREE,
  KEY `idx_upload_time` (`upload_time`) USING BTREE,
  KEY `idx_work_order` (`work_order_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `sys_log`;
CREATE TABLE `sys_log` (
  `id` int NOT NULL AUTO_INCREMENT,
  `time` datetime DEFAULT NULL,
  `operation` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `operator` smallint DEFAULT NULL,
  `operator_type` decimal(1,0) NOT NULL,
  `target` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `resource_type` varchar(64) DEFAULT '常规业务' COMMENT '资源类型',
  `client_ip` varchar(64) DEFAULT '127.0.0.1' COMMENT '终端IP',
  `status` varchar(32) DEFAULT '成功' COMMENT '操作状态',
  `details` varchar(500) DEFAULT '' COMMENT '操作详情',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `warnings`;
CREATE TABLE `warnings` (
  `id` int NOT NULL AUTO_INCREMENT,
  `axle_code` varchar(64) DEFAULT NULL COMMENT '半轴编号',
  `create_time` datetime DEFAULT NULL,
  `level` tinyint DEFAULT NULL,
  `type` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL,
  `category` varchar(64) DEFAULT NULL COMMENT '质量类别',
  `content` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;
DROP TABLE IF EXISTS `work_order`;
CREATE TABLE `work_order` (
  `id` smallint NOT NULL AUTO_INCREMENT,
  `is_deleted` decimal(1,0) DEFAULT '0',
  `create_time` datetime DEFAULT NULL,
  `create_id` int DEFAULT NULL,
  `current_num` int DEFAULT NULL,
  `detect_sum` int DEFAULT NULL,
  `is_over` decimal(1,0) DEFAULT '0',
  `finish_time` datetime DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `update_id` int DEFAULT NULL,
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;

-- ============================================================================
-- 二、checkInfo 表
-- 代码 Check 实体（@TableName("checkInfo")）在用，但原库中缺失，按实体补建
-- 注意：Linux 下 MySQL 表名大小写敏感，表名必须是 checkInfo
-- ============================================================================

DROP TABLE IF EXISTS `checkInfo`;
CREATE TABLE `checkInfo` (
  `id` int NOT NULL AUTO_INCREMENT,
  `defectnum` int DEFAULT '0' COMMENT '缺陷总数',
  `time` datetime DEFAULT NULL COMMENT '检测时间',
  `storage_path` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '结果图路径',
  `kl` int DEFAULT '0' COMMENT 'kl 类别缺陷数',
  `jz` int DEFAULT '0' COMMENT 'jz 类别缺陷数',
  `ds` int DEFAULT '0' COMMENT 'ds 类别缺陷数',
  `hh` int DEFAULT '0' COMMENT 'hh 类别缺陷数',
  `bk` int DEFAULT '0' COMMENT 'bk 类别缺陷数',
  `yh` int DEFAULT '0' COMMENT 'yh 类别缺陷数',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;

-- ============================================================================
-- 三、初始数据
-- ============================================================================

-- 管理员账号：admin / 密码 123456
-- 密码在库中存 MD5（登录逻辑 LoginController 使用 DigestUtils.md5DigestAsHex）
-- 部署后请立即在「个人中心」修改密码
INSERT INTO `manager` (`account`, `password`, `phone_number`, `name`, `email`)
VALUES ('admin', 'e10adc3949ba59abbe56e057f20f883e', '13800000000', '系统管理员', 'admin@example.com');

-- 缺陷类别：代号与 AI 检测输出的 category 字段保持一致（kl/jz/ds/hh/bk/yh）
-- 如需界面显示中文名，部署后执行：UPDATE defection_category SET name='开裂' WHERE name='kl';
INSERT INTO `defection_category` (`name`, `count`, `create_time`) VALUES
('kl', 0, NOW()),
('jz', 0, NOW()),
('ds', 0, NOW()),
('hh', 0, NOW()),
('bk', 0, NOW()),
('yh', 0, NOW());

-- 设备、操作员、API Key、模型、工单等业务数据请在系统界面中创建
-- 操作员密码使用 DES 加密（EncryptionUtil），不要手工写明文

SET FOREIGN_KEY_CHECKS = 1;