-- T6.2 中台 Canonical 模型：脱敏收件人 / 物流单 / 售后单（06 文档 §4）
-- 原则：ERP 内部只认统一模型；平台差异收敛在适配器 + 敏感网关；主库不落收件人明文（硬约束6）。

-- 订单收件人脱敏（主库不落明文；SELF 存 AES 密文、PDD_PROXY 存代理密文/隐私号；
-- 明文只在敏感网关 forShipping 一步还原，其它模块一律拿脱敏视图）
CREATE TABLE order_recipient (
    order_id       BIGINT       NOT NULL PRIMARY KEY COMMENT '订单ID(1:1)',
    name_enc       VARCHAR(256) NULL COMMENT '姓名密文(SELF=AES / PDD_PROXY=代理密文)',
    phone_enc      VARCHAR(256) NULL COMMENT '电话密文，或隐私号占位',
    addr_enc       VARCHAR(1024) NULL COMMENT '地址密文',
    privacy_no     VARCHAR(64)  NULL COMMENT '平台隐私号(有则优先呼叫，不需解密)',
    decrypt_source VARCHAR(16)  NOT NULL COMMENT 'SELF 本网关AES可解 / PDD_PROXY 仅拼多多云代理可解',
    created_at     DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT='订单收件人脱敏(canonical，明文只在敏感网关内还原)' DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 物流单（canonical，与平台无关；成本口径仍在 shipment，本表管状态生命周期+轨迹）
CREATE TABLE logistics_order (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    order_id    BIGINT       NOT NULL,
    channel     VARCHAR(16)  NOT NULL,
    carrier     VARCHAR(32)  NULL,
    tracking_no VARCHAR(64)  NULL,
    status      VARCHAR(16)  NOT NULL COMMENT 'CREATED/SHIPPED/IN_TRANSIT/SIGNED/EXCEPTION',
    pushed_at   DATETIME     NULL COMMENT '发货回传时间',
    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_order (order_id),
    KEY idx_track (tracking_no)
) COMMENT='物流单(canonical)' DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 售后单（退款/退货/换货，canonical；AfterSaleAdapter 拉单/回调落此，
-- (channel, channel_as_no) 幂等去重；退货入库联动一书一码留 T6.3）
CREATE TABLE after_sale_order (
    id            BIGINT       AUTO_INCREMENT PRIMARY KEY,
    channel       VARCHAR(16)  NOT NULL,
    channel_as_no VARCHAR(64)  NOT NULL COMMENT '平台售后单号',
    order_id      BIGINT       NULL COMMENT '关联本地订单(按平台单号回查)',
    type          VARCHAR(16)  NOT NULL COMMENT 'REFUND_ONLY/RETURN_REFUND/EXCHANGE',
    status        VARCHAR(16)  NOT NULL COMMENT 'PENDING/AGREED/REJECTED/CLOSED',
    reason        VARCHAR(128) NULL,
    refund_amount DECIMAL(10,2) NULL,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_ch_as (channel, channel_as_no),
    KEY idx_order (order_id)
) COMMENT='售后单(canonical)' DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
