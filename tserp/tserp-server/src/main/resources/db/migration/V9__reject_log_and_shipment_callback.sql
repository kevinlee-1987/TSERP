-- 分拣打回/报废台账：decision≠IN 不产实例码，仅留痕（此前只打日志）
CREATE TABLE reject_log (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id  VARCHAR(64)  NOT NULL COMMENT 'PDA 幂等键',
    isbn13      CHAR(13)     NULL,
    grade       VARCHAR(8)   NULL COMMENT '品相码',
    decision    VARCHAR(16)  NOT NULL COMMENT 'REJECT 打回 / SCRAP 报废',
    defect_tags VARCHAR(512) NULL COMMENT '缺陷标签(JSON)，作打回/报废原因',
    batch_id    BIGINT       NULL COMMENT '采购批次',
    operator_id BIGINT       NULL COMMENT '分拣员',
    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_req (request_id),
    KEY idx_isbn (isbn13),
    KEY idx_time (created_at)
) COMMENT='分拣打回/报废台账' DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 发货回传失败补传队列：pushShipment 失败落此，定时/人工重试（此前失败仅 log）
CREATE TABLE shipment_callback (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id         BIGINT       NOT NULL,
    channel          VARCHAR(16)  NOT NULL,
    channel_order_no VARCHAR(64)  NOT NULL,
    carrier          VARCHAR(32)  NULL,
    tracking_no      VARCHAR(64)  NULL,
    status           VARCHAR(16)  NOT NULL COMMENT 'PENDING/SUCCESS/FAILED',
    attempts         INT          DEFAULT 0,
    last_error       VARCHAR(512) NULL,
    next_retry_at    DATETIME     NULL,
    created_at       DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_order (order_id),
    KEY idx_retry (status, next_retry_at)
) COMMENT='发货回传失败补传队列' DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
