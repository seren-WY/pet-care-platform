/*
 Navicat Premium Dump SQL

 Source Server         : ww
 Source Server Type    : MySQL
 Source Server Version : 80045 (8.0.45)
 Source Host           : localhost:3306
 Source Schema         : pet_care

 Target Server Type    : MySQL
 Target Server Version : 80045 (8.0.45)
 File Encoding         : 65001

 Date: 25/12/2026 19:00:57
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for access_credential
-- ----------------------------
DROP TABLE IF EXISTS `access_credential`;
CREATE TABLE `access_credential`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `credential_str` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'PENDING',
  `effective_time` datetime NULL DEFAULT NULL,
  `expire_time` datetime NULL DEFAULT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of access_credential
-- ----------------------------
INSERT INTO `access_credential` VALUES (1, 1, 'dc8e972b', 'ACTIVE', '2026-12-18 00:01:36', '2026-12-18 01:01:36', '2026-12-18 00:28:38');
INSERT INTO `access_credential` VALUES (2, 2, 'd5b5d347', 'ACTIVE', '2026-12-18 00:07:31', '2026-12-18 01:07:31', '2026-12-18 00:32:54');
INSERT INTO `access_credential` VALUES (3, 3, '7b6ccf48', 'PENDING', NULL, NULL, '2026-12-18 00:44:08');
INSERT INTO `access_credential` VALUES (4, 5, 'ea7994d9', 'ACTIVE', '2026-12-19 14:00:06', '2026-12-19 15:00:06', '2026-12-19 14:28:33');

-- ----------------------------
-- Table structure for cancel_apply
-- ----------------------------
DROP TABLE IF EXISTS `cancel_apply`;
CREATE TABLE `cancel_apply`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `apply_user_id` bigint NOT NULL COMMENT '申请用户ID',
  `apply_role` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'PET_OWNER(取消)/SITTER(退单)',
  `reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '必填原因',
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
  `audit_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '管理员审核备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cancel_apply
-- ----------------------------
INSERT INTO `cancel_apply` VALUES (1, 4, 1, 'PET_OWNER', '临时出差取消', 'APPROVED', '同意', '2026-12-19 14:24:53');

-- ----------------------------
-- Table structure for evaluation
-- ----------------------------
DROP TABLE IF EXISTS `evaluation`;
CREATE TABLE `evaluation`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  `sitter_id` bigint NOT NULL,
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `attitude_score` tinyint NULL DEFAULT NULL COMMENT '服务态度1-5',
  `completion_score` tinyint NULL DEFAULT NULL COMMENT '任务完成度1-5',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of evaluation
-- ----------------------------
INSERT INTO `evaluation` VALUES (1, 2, 2, 2, '很负责', 5, 5, '2026-12-18 00:42:05');

-- ----------------------------
-- Table structure for exception_report
-- ----------------------------
DROP TABLE IF EXISTS `exception_report`;
CREATE TABLE `exception_report`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `sitter_id` bigint NOT NULL,
  `level` varchar(5) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'L1/L2/L3',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'OPEN',
  `handle_result` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of exception_report
-- ----------------------------
INSERT INTO `exception_report` VALUES (1, 5, 2, 'L2', '宠物呕吐', 'CLOSED', '已处理', '2026-12-19 14:31:28');

-- ----------------------------
-- Table structure for health_snapshot
-- ----------------------------
DROP TABLE IF EXISTS `health_snapshot`;
CREATE TABLE `health_snapshot`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `pet_id` bigint NOT NULL,
  `mental_state` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '精神状态',
  `skin_wound` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '皮肤外伤',
  `vomit_diarrhea` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '近期呕吐/腹泻',
  `medication_record` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用药记录',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of health_snapshot
-- ----------------------------
INSERT INTO `health_snapshot` VALUES (1, 1, 1, '正常', '无', '无', '无', '2026-12-18 00:28:38');
INSERT INTO `health_snapshot` VALUES (2, 2, 1, '正常', '无', '无', '无', '2026-12-18 00:32:54');
INSERT INTO `health_snapshot` VALUES (3, 3, 1, '正常', '无', '无', '无', '2026-12-18 00:44:08');
INSERT INTO `health_snapshot` VALUES (4, 4, 1, '正常', '无', '无', '无', '2026-12-19 14:23:51');
INSERT INTO `health_snapshot` VALUES (5, 5, 1, '正常', '无', '无', '无', '2026-12-19 14:28:33');

-- ----------------------------
-- Table structure for pet
-- ----------------------------
DROP TABLE IF EXISTS `pet`;
CREATE TABLE `pet`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner_id` bigint NOT NULL,
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'CAT/DOG/OTHER',
  `age` int NULL DEFAULT NULL,
  `is_timid` tinyint NULL DEFAULT 0 COMMENT '是否胆小',
  `is_aggressive` tinyint NULL DEFAULT 0 COMMENT '是否攻击性',
  `medication_note` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '喂药要求',
  `allergy_note` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '过敏备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of pet
-- ----------------------------

-- ----------------------------
-- Table structure for service_check_record
-- ----------------------------
DROP TABLE IF EXISTS `service_check_record`;
CREATE TABLE `service_check_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_id` bigint NOT NULL,
  `photo_pass` tinyint NULL DEFAULT 0,
  `time_pass` tinyint NULL DEFAULT 0,
  `duration_pass` tinyint NULL DEFAULT 0,
  `checklist_pass` tinyint NULL DEFAULT 0,
  `score` int NULL DEFAULT 0,
  `low_score_flag` tinyint NULL DEFAULT 0,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `report_id`(`report_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of service_check_record
-- ----------------------------
INSERT INTO `service_check_record` VALUES (1, 1, 1, 1, 1, 1, 100, 0);

-- ----------------------------
-- Table structure for service_order
-- ----------------------------
DROP TABLE IF EXISTS `service_order`;
CREATE TABLE `service_order`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner_id` bigint NOT NULL,
  `sitter_id` bigint NULL DEFAULT NULL,
  `service_type_id` bigint NOT NULL,
  `pet_id` bigint NOT NULL,
  `status` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PENDING_ACCEPT',
  `appointment_time` datetime NOT NULL,
  `access_method` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'KEY/PASSWORD',
  `amount` decimal(10, 2) NULL DEFAULT NULL,
  `settle_status` tinyint NULL DEFAULT 0,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of service_order
-- ----------------------------
INSERT INTO `service_order` VALUES (1, 1, 2, 3, 1, 'CREDENTIAL_ACTIVE', '2026-12-18 10:00:00', 'PASSWORD', 50.00, 0, '2026-12-18 00:28:37');
INSERT INTO `service_order` VALUES (2, 1, 2, 3, 1, 'EVALUATED', '2026-12-18 10:00:00', 'PASSWORD', 50.00, 0, '2026-12-18 00:32:54');
INSERT INTO `service_order` VALUES (3, 1, NULL, 3, 1, 'PENDING_ACCEPT', '2026-12-18 10:00:00', 'PASSWORD', 50.00, 0, '2026-12-18 00:44:08');
INSERT INTO `service_order` VALUES (4, 1, 2, 3, 1, 'CANCELLED', '2026-12-19 10:00:00', 'KEY', 50.00, 0, '2026-12-19 14:23:51');
INSERT INTO `service_order` VALUES (5, 1, 2, 3, 1, 'IN_SERVICE', '2026-12-18 10:00:00', 'PASSWORD', 50.00, 0, '2026-12-19 14:28:33');

-- ----------------------------
-- Table structure for service_record
-- ----------------------------
DROP TABLE IF EXISTS `service_record`;
CREATE TABLE `service_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `sitter_id` bigint NOT NULL,
  `checkin_time` datetime NULL DEFAULT NULL,
  `checkout_time` datetime NULL DEFAULT NULL,
  `duration` int NULL DEFAULT NULL COMMENT '分钟',
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'ONGOING',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of service_record
-- ----------------------------
INSERT INTO `service_record` VALUES (1, 2, 2, '2026-12-18 00:38:14', '2026-12-18 00:39:03', 30, 'FINISHED');
INSERT INTO `service_record` VALUES (2, 5, 2, '2026-12-19 14:30:37', NULL, NULL, 'ONGOING');

-- ----------------------------
-- Table structure for service_report
-- ----------------------------
DROP TABLE IF EXISTS `service_report`;
CREATE TABLE `service_report`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `service_record_id` bigint NOT NULL,
  `order_id` bigint NOT NULL,
  `photo_count` int NULL DEFAULT 0,
  `checklist_json` json NULL COMMENT '必检项勾选',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `exception_flag` tinyint NULL DEFAULT 0,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `service_record_id`(`service_record_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of service_report
-- ----------------------------
INSERT INTO `service_report` VALUES (1, 1, 2, 4, '{\"feed\": true, \"water\": true, \"litter\": true, \"window\": true}', '服务完成', 0, '2026-12-18 00:39:40');

-- ----------------------------
-- Table structure for service_type
-- ----------------------------
DROP TABLE IF EXISTS `service_type`;
CREATE TABLE `service_type`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '上门喂养/代遛',
  `min_duration` int NULL DEFAULT NULL COMMENT '最低服务分钟数',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of service_type
-- ----------------------------
INSERT INTO `service_type` VALUES (3, '上门喂养', 20, '喂猫/喂食换水铲屎');
INSERT INTO `service_type` VALUES (4, '代遛', 30, '遛狗');

-- ----------------------------
-- Table structure for settlement
-- ----------------------------
DROP TABLE IF EXISTS `settlement`;
CREATE TABLE `settlement`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `amount` decimal(10, 2) NULL DEFAULT NULL,
  `status` tinyint NULL DEFAULT 0 COMMENT '0未结算 1已结算',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of settlement
-- ----------------------------

-- ----------------------------
-- Table structure for sitter_tag
-- ----------------------------
DROP TABLE IF EXISTS `sitter_tag`;
CREATE TABLE `sitter_tag`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tag_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of sitter_tag
-- ----------------------------

-- ----------------------------
-- Table structure for sitter_tag_rel
-- ----------------------------
DROP TABLE IF EXISTS `sitter_tag_rel`;
CREATE TABLE `sitter_tag_rel`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `sitter_id` bigint NOT NULL,
  `tag_id` bigint NOT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sitter_tag`(`sitter_id` ASC, `tag_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of sitter_tag_rel
-- ----------------------------

-- ----------------------------
-- Table structure for user
-- ----------------------------
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `role` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'PET_OWNER/SITTER/ADMIN',
  `real_name_status` tinyint NULL DEFAULT 0 COMMENT '0未认证 1已认证',
  `audit_status` tinyint NULL DEFAULT 0 COMMENT '0待审核 1通过 2驳回',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `username`(`username` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user
-- ----------------------------
INSERT INTO `user` VALUES (1, 'owner1', '123456', '13800000001', 'PET_OWNER', 0, 0, '2026-12-18 00:21:03');
INSERT INTO `user` VALUES (2, 'sitter1', '123456', '13800000002', 'SITTER', 0, 0, '2026-12-18 00:21:57');
INSERT INTO `user` VALUES (3, 'owner2', '123456', '13800000001', 'PET_OWNER', 0, 0, '2026-12-18 00:25:46');
INSERT INTO `user` VALUES (4, 'sitter2', '123456', '13800000002', 'SITTER', 0, 0, '2026-12-18 00:26:45');

SET FOREIGN_KEY_CHECKS = 1;
