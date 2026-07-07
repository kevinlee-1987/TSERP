-- 渠道发布配置：记住 per-ISBN 的类目选择 + 字段 override（1688 发布编辑器用）。
-- 发某本书到某渠道，编辑器手选的叶子类目 + 逐本改的字段（件重尺/发货时间/catProp 手改值）记在这，下次同书自动预填。
CREATE TABLE channel_publish_config (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  channel      VARCHAR(16) NOT NULL,           -- ALIBABA_1688
  isbn13       CHAR(13) NOT NULL,
  category_id  BIGINT,                         -- 记住的叶子类目 ID
  payload_json JSON,                           -- 记住的字段 override（Ali1688PublishForm 的可编辑值）
  created_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_ch_isbn (channel, isbn13)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='渠道发布配置(记住 per-ISBN 类目+字段)';
