-- =============================================================
-- 游戏陪玩订单评价系统 · 建库脚本（MySQL 8.0）
-- 版本：v1.0    对应标签 v1.0
-- 用法：mysql -uroot -p < db/schema.sql
-- 说明：本脚本只建结构与索引，不含业务数据；初始化演示数据见 db/seed.sql
-- =============================================================

DROP DATABASE IF EXISTS gameplayorder;
CREATE DATABASE gameplayorder DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE gameplayorder;

-- -------------------------------------------------------------
-- 用户表
-- 口令字段长度 100：PBKDF2 摘要串形如 pbkdf2$120000$<24字符盐>$<44字符摘要>，
-- 早期版本按 MD5 的 32 位设计为 VARCHAR(64)，扩容后历史数据仍兼容。
-- -------------------------------------------------------------
CREATE TABLE `user` (
    id          INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL               COMMENT '登录名',
    password    VARCHAR(100) NOT NULL               COMMENT '口令摘要：PBKDF2 加盐迭代；兼容历史 MD5',
    nickname    VARCHAR(50)  NOT NULL               COMMENT '昵称',
    phone       VARCHAR(20)                         COMMENT '手机号',
    role        TINYINT      NOT NULL DEFAULT 0     COMMENT '角色：0普通用户 1陪玩师 2管理员',
    create_time DATETIME     NOT NULL               COMMENT '注册时间',
    UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB COMMENT '用户表';

-- -------------------------------------------------------------
-- 陪玩师表
-- user_id 唯一：一个账号只能有一条入驻记录（业务规则"不能重复申请"的库级兜底）
-- avg_score 为反范式冗余字段，由 review 表聚合刷新，理由见数据库设计说明书 3.4
-- -------------------------------------------------------------
CREATE TABLE playmate (
    id        INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    user_id   INT           NOT NULL           COMMENT '关联用户 id',
    game_name VARCHAR(50)   NOT NULL           COMMENT '擅长游戏',
    area      VARCHAR(50)   NOT NULL           COMMENT '大区/段位',
    price     DECIMAL(10,2) NOT NULL           COMMENT '每小时价格',
    intro     VARCHAR(255)                     COMMENT '个人简介',
    status    TINYINT       NOT NULL DEFAULT 0 COMMENT '状态：0待审核 1通过 2驳回',
    avg_score DECIMAL(3,1)  NOT NULL DEFAULT 0 COMMENT '平均评分（由评价聚合）',
    UNIQUE KEY uk_playmate_user (user_id),
    KEY idx_playmate_status_game (status, game_name),
    KEY idx_playmate_avg (avg_score),
    CONSTRAINT fk_playmate_user FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE=InnoDB COMMENT '陪玩师表';

-- -------------------------------------------------------------
-- 订单表
-- 索引与查询一一对应：
--   idx_orders_user      -> 我的订单（WHERE user_id=? [AND status=?] ORDER BY order_time DESC）
--   idx_orders_playmate  -> 陪玩师接单列表（WHERE playmate_id? 实际按 p.user_id 联表，见设计文档）
--   idx_orders_status    -> 管理员按状态筛选
-- -------------------------------------------------------------
CREATE TABLE orders (
    id           INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    order_no     VARCHAR(32)   NOT NULL           COMMENT '订单号',
    user_id      INT           NOT NULL           COMMENT '下单用户 id',
    playmate_id  INT           NOT NULL           COMMENT '陪玩师 id',
    order_time   DATETIME      NOT NULL           COMMENT '下单时间',
    appoint_time DATETIME      NOT NULL           COMMENT '预约时间',
    hours        INT           NOT NULL           COMMENT '陪玩时长（小时）',
    total_money  DECIMAL(10,2) NOT NULL           COMMENT '总金额',
    remark       VARCHAR(255)                     COMMENT '备注',
    status       TINYINT       NOT NULL DEFAULT 0 COMMENT '状态：0待接单 1已接单 2进行中 3待评价 4已完成 5已取消',
    finish_time  DATETIME                         COMMENT '完成时间',
    UNIQUE KEY uk_orders_no (order_no),
    KEY idx_orders_user (user_id, status, order_time),
    KEY idx_orders_playmate (playmate_id, status, order_time),
    KEY idx_orders_status_time (status, order_time),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES `user` (id),
    CONSTRAINT fk_orders_playmate FOREIGN KEY (playmate_id) REFERENCES playmate (id)
) ENGINE=InnoDB COMMENT '订单表';

-- -------------------------------------------------------------
-- 评价表
-- order_id 唯一：一单一评，重复评价由库级约束兜底（应用层先查后插，两者互补）
-- -------------------------------------------------------------
CREATE TABLE review (
    id          INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    order_id    INT          NOT NULL           COMMENT '订单 id',
    user_id     INT          NOT NULL           COMMENT '评价用户 id',
    playmate_id INT          NOT NULL           COMMENT '被评价陪玩师 id',
    score       TINYINT      NOT NULL           COMMENT '评分 1-5',
    content     VARCHAR(255)                    COMMENT '评价内容',
    create_time DATETIME     NOT NULL           COMMENT '评价时间',
    UNIQUE KEY uk_review_order (order_id),
    KEY idx_review_playmate_time (playmate_id, create_time),
    CONSTRAINT fk_review_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_review_playmate FOREIGN KEY (playmate_id) REFERENCES playmate (id),
    CONSTRAINT ck_review_score CHECK (score BETWEEN 1 AND 5)
) ENGINE=InnoDB COMMENT '评价表';

-- -------------------------------------------------------------
-- 结算表
-- order_id 唯一：一笔订单只结算一次，避免重复入账
-- -------------------------------------------------------------
CREATE TABLE settlement (
    id              INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    order_id        INT           NOT NULL           COMMENT '订单 id',
    total_money     DECIMAL(10,2) NOT NULL           COMMENT '订单总金额',
    platform_rate   DECIMAL(4,2)  NOT NULL           COMMENT '平台抽成比例（如 0.20）',
    playmate_income DECIMAL(10,2) NOT NULL           COMMENT '陪玩师收入',
    settle_time     DATETIME      NOT NULL           COMMENT '结算时间',
    UNIQUE KEY uk_settlement_order (order_id),
    KEY idx_settlement_time (settle_time),
    CONSTRAINT fk_settlement_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB COMMENT '结算表';
