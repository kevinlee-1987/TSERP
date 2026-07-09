-- 图书实例实拍图（一书一码 ↔ 一书一拍）。实拍图绑 book_item，不绑 listing。
-- SINGLE 上架主图取此；AGGR 上架主图用 book_catalog.coverUrl（参考图），实拍随货。
CREATE TABLE book_item_image (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_id     BIGINT NOT NULL,                         -- book_item.id
  orig_key    VARCHAR(255),                            -- 原图存储 key（可回溯重处理）
  url         VARCHAR(512) NOT NULL,                   -- 优化后(渠道规格)图 URL
  sort        INT NOT NULL DEFAULT 0,                  -- 展示顺序
  is_main     TINYINT NOT NULL DEFAULT 0,              -- 1=主图
  created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_item (item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='图书实例实拍图(一书一拍)';
