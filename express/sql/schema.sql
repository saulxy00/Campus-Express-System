-- =============================================================
-- 校园快递代取 · 数据库建表脚本
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 -e "source D:/campus-express/express/sql/schema.sql"
-- 说明：脚本可重复执行（先 DROP 再 CREATE），执行后业务表为空。
-- 本版已去掉“30 分钟送达时限”“信用分”“丢件赔付”，相关表字段已从库中删除。
-- =============================================================
SET NAMES utf8mb4;
USE campus_express;

-- 旧表里可能还留着上一版设计的外键（如 t_review -> t_order），
-- 先关掉外键检查统一删表，再按新设计重建，脚本才能反复执行。
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS t_review;
DROP TABLE IF EXISTS t_order;
DROP TABLE IF EXISTS t_wallet_flow;
DROP TABLE IF EXISTS t_message;
SET FOREIGN_KEY_CHECKS = 1;

-- -------------------------------------------------------------
-- 1. 用户表补“余额”字段（已有 t_user 只需执行一次）
--    余额放在用户表而不是单独钱包表：一个用户只有一个钱包，
--    拆表反而多一次 join，课程设计里没有收益。
-- -------------------------------------------------------------
-- MySQL 8 的 ADD COLUMN 不支持 IF NOT EXISTS，这里用 information_schema 判断后动态执行，
-- 保证脚本可以反复跑（答辩现场重跑不会报 Duplicate column）。
SET @has_balance := (SELECT COUNT(*) FROM information_schema.columns
                     WHERE table_schema = 'campus_express' AND table_name = 't_user' AND column_name = 'balance');
SET @ddl := IF(@has_balance = 0,
               'ALTER TABLE t_user ADD COLUMN balance DECIMAL(10,2) NOT NULL DEFAULT 100.00 COMMENT ''账户余额（元）''',
               'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- -------------------------------------------------------------
-- 2. 订单表
--    主键用订单号（KD+日期+序列），业务上本来就要展示，
--    用它当主键比自增 id 更适合，前端/客服报单号就能定位。
--    point 是 MySQL 的空间类型关键字，所以取件点列名叫 pick_point。
-- -------------------------------------------------------------
CREATE TABLE t_order (
  order_no        VARCHAR(32)   NOT NULL COMMENT '订单号 KD20261214001',
  publisher_id    BIGINT        NOT NULL COMMENT '发布者（付款方）',
  courier_id      BIGINT        NULL     COMMENT '代取员，抢单前为空',
  receiver        VARCHAR(20)   NOT NULL COMMENT '收件人姓名',
  pick_point      VARCHAR(50)   NOT NULL COMMENT '取件点（驿站）',
  building        VARCHAR(30)   NOT NULL COMMENT '送达楼栋',
  room            VARCHAR(20)   NOT NULL COMMENT '房间号',
  weight          DECIMAL(5,2)  NOT NULL COMMENT '重量(kg)，用于计价',
  declared_value  DECIMAL(10,2) NOT NULL COMMENT '申报物品价值(0.01-200)',
  reward          DECIMAL(10,2) NOT NULL COMMENT '代取费，后端按重量重算',
  status          VARCHAR(16)   NOT NULL DEFAULT '待接单',
  pick_code       VARCHAR(32)   NOT NULL COMMENT '取件码（敏感，仅代取员可见）',
  tracking_no     VARCHAR(40)   NOT NULL COMMENT '快递单号',
  remark          VARCHAR(255)  NULL     COMMENT '备注',
  proof_image     VARCHAR(255)  NOT NULL COMMENT '购买凭证图片，一律必传',
  photo           VARCHAR(255)  NULL     COMMENT '面单照片（可选）',
  courier_note    VARCHAR(255)  NULL     COMMENT '代取员送达留言',
  deliver_image   VARCHAR(255)  NULL     COMMENT '送达照片，送达时必传',
  deliver_time    DATETIME      NULL,
  picked_at       DATETIME      NULL     COMMENT '出库时间',
  accept_time     DATETIME      NULL     COMMENT '抢单时间',
  finish_time     DATETIME      NULL     COMMENT '完成/取消时间',
  cancel_reason   VARCHAR(100)  NULL     COMMENT '取消原因',
  create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (order_no),
  KEY idx_publisher (publisher_id),
  KEY idx_courier (courier_id),
  KEY idx_status_time (status, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='代取订单';

-- -------------------------------------------------------------
-- 3. 钱包流水表
--    amount 带符号：收入为正、支出为负。
--    只记流水不回改历史，balance_after 记录当次操作后的余额，方便对账。
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_wallet_flow;
CREATE TABLE t_wallet_flow (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  user_id       BIGINT        NOT NULL,
  type          VARCHAR(16)   NOT NULL COMMENT 'escrow托管/refund退款/income收益/recharge充值/withdraw提现',
  amount        DECIMAL(10,2) NOT NULL COMMENT '带符号金额',
  balance_after DECIMAL(10,2) NOT NULL COMMENT '操作后余额',
  order_no      VARCHAR(32)   NULL,
  remark        VARCHAR(255)  NULL,
  create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_user (user_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='钱包流水';

-- -------------------------------------------------------------
-- 4. 评价表：一单双方各评一次，用 (order_no, rater_id) 唯一索引兜底防重复
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_review;
CREATE TABLE t_review (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  order_no    VARCHAR(32)  NOT NULL,
  rater_id    BIGINT       NOT NULL COMMENT '评价人',
  target_id   BIGINT       NOT NULL COMMENT '被评价人',
  role        VARCHAR(10)  NOT NULL COMMENT 'publisher=发布者评代取员，courier=代取员评发布者',
  stars       TINYINT      NOT NULL COMMENT '1-5 星',
  content     VARCHAR(255) NULL,
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_rater (order_no, rater_id),
  KEY idx_target (target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单评价';

-- -------------------------------------------------------------
-- 5. 站内消息表：所有关键节点由后端自动写入，保证双方都能看到进展
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_message;
CREATE TABLE t_message (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       NOT NULL COMMENT '收件人',
  title       VARCHAR(100) NOT NULL,
  content     VARCHAR(500) NULL,
  type        VARCHAR(20)  NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/ORDER/WALLET/REVIEW',
  order_no    VARCHAR(32)  NULL,
  read_flag   TINYINT      NOT NULL DEFAULT 0 COMMENT '0未读 1已读',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_user_read (user_id, read_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息';

-- 旧的实验表（t_wallet / t_wallet_log）已被 t_user.balance + t_wallet_flow 取代
DROP TABLE IF EXISTS t_wallet;
DROP TABLE IF EXISTS t_wallet_log;