
/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
DROP TABLE IF EXISTS `t_message`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `t_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '收件人',
  `title` varchar(100) NOT NULL,
  `content` varchar(500) DEFAULT NULL,
  `type` varchar(20) NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/ORDER/WALLET/REVIEW',
  `order_no` varchar(32) DEFAULT NULL,
  `read_flag` tinyint NOT NULL DEFAULT '0' COMMENT '0未读 1已读',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`,`read_flag`)
) ENGINE=InnoDB AUTO_INCREMENT=36 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内消息';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `t_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `t_order` (
  `order_no` varchar(32) NOT NULL COMMENT '订单号 KD20261214001',
  `publisher_id` bigint NOT NULL COMMENT '发布者（付款方）',
  `courier_id` bigint DEFAULT NULL COMMENT '代取员，抢单前为空',
  `receiver` varchar(20) NOT NULL COMMENT '收件人姓名',
  `pick_point` varchar(50) NOT NULL COMMENT '取件点（驿站）',
  `building` varchar(30) NOT NULL COMMENT '送达楼栋',
  `room` varchar(20) NOT NULL COMMENT '房间号',
  `weight` decimal(5,2) NOT NULL COMMENT '重量(kg)，用于计价',
  `declared_value` decimal(10,2) NOT NULL COMMENT '申报物品价值(0.01-200)，丢件赔付依据',
  `reward` decimal(10,2) NOT NULL COMMENT '代取费，后端按重量重算',
  `status` varchar(16) NOT NULL DEFAULT '待接单',
  `pick_code` varchar(32) NOT NULL COMMENT '取件码（敏感，仅代取员可见）',
  `tracking_no` varchar(40) NOT NULL COMMENT '快递单号',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `proof_image` varchar(255) NOT NULL COMMENT '购买凭证图片，一律必传',
  `photo` varchar(255) DEFAULT NULL COMMENT '面单照片（可选）',
  `courier_note` varchar(255) DEFAULT NULL COMMENT '代取员送达留言',
  `deliver_image` varchar(255) DEFAULT NULL COMMENT '送达照片，送达时必传',
  `deliver_time` datetime DEFAULT NULL,
  `picked_at` datetime DEFAULT NULL COMMENT '出库时间，超时与丢件判定起点',
  `accept_time` datetime DEFAULT NULL COMMENT '抢单时间',
  `finish_time` datetime DEFAULT NULL COMMENT '完成/丢件时间',
  `cancel_reason` varchar(100) DEFAULT NULL COMMENT '取消原因',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`order_no`),
  KEY `idx_publisher` (`publisher_id`),
  KEY `idx_courier` (`courier_id`),
  KEY `idx_status_time` (`status`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='代取订单';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `t_review`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `t_review` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(32) NOT NULL,
  `rater_id` bigint NOT NULL COMMENT '评价人',
  `target_id` bigint NOT NULL COMMENT '被评价人',
  `role` varchar(10) NOT NULL COMMENT 'publisher=发布者评代取员，courier=代取员评发布者',
  `stars` tinyint NOT NULL COMMENT '1-5 星',
  `content` varchar(255) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_rater` (`order_no`,`rater_id`),
  KEY `idx_target` (`target_id`)
) ENGINE=InnoDB AUTO_INCREMENT=12 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单评价';
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `t_token`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `t_token` (
  `token` varchar(64) NOT NULL,
  `user_id` bigint NOT NULL,
  `expire_at` datetime NOT NULL,
  `created_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`token`),
  KEY `idx_token_user` (`user_id`),
  CONSTRAINT `fk_token_user` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `t_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `t_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `openid` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nickname` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `avatar` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `real_name` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `role` tinyint DEFAULT '0' COMMENT '0学生 1代取员 2管理员',
  `status` tinyint DEFAULT '1',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `identity_no` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '学号/工号',
  `doc_url` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '证件照片URL',
  `verified` tinyint NOT NULL DEFAULT '0' COMMENT '0未实名 1已实名',
  `balance` decimal(10,2) NOT NULL DEFAULT '100.00' COMMENT '账户余额（元）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `openid` (`openid`),
  UNIQUE KEY `uk_identity_no` (`identity_no`)
) ENGINE=InnoDB AUTO_INCREMENT=9009 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `t_wallet_flow`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `t_wallet_flow` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `type` varchar(16) NOT NULL COMMENT 'escrow托管/refund退款/income收益/compensation赔付收入/compensate_out赔付支出/recharge充值/withdraw提现',
  `amount` decimal(10,2) NOT NULL COMMENT '带符号金额',
  `balance_after` decimal(10,2) NOT NULL COMMENT '操作后余额',
  `order_no` varchar(32) DEFAULT NULL,
  `remark` varchar(255) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`,`id`)
) ENGINE=InnoDB AUTO_INCREMENT=34 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='钱包流水';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

