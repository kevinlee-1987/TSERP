-- =====================================================
-- TSERP V1 初始化 DDL（依据 03-开发文档-后端.md 第 4 节）
-- =====================================================

-- 书目（ISBN 维度）
CREATE TABLE book_catalog (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  isbn13 CHAR(13) NOT NULL,
  title VARCHAR(256) NOT NULL,
  subtitle VARCHAR(256),
  author VARCHAR(256), translator VARCHAR(128),
  publisher VARCHAR(128),
  edition VARCHAR(32), impression VARCHAR(32),
  pub_year SMALLINT, format VARCHAR(16), binding VARCHAR(16), pages INT,
  orig_price DECIMAL(10,2),
  cover_url VARCHAR(512), summary TEXT,
  source VARCHAR(16) NOT NULL DEFAULT 'manual', -- kongfz/juhe/manual/ai
  status VARCHAR(16) NOT NULL DEFAULT 'normal', -- normal/pending/blacklist
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0,
  UNIQUE KEY uk_isbn (isbn13)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 孔网价格快照
CREATE TABLE price_snapshot (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  isbn13 CHAR(13) NOT NULL,
  min_price DECIMAL(10,2), median_price DECIMAL(10,2), max_price DECIMAL(10,2),
  on_sale_count INT,
  source VARCHAR(16) DEFAULT 'kongfz',
  captured_at DATETIME NOT NULL,
  KEY idx_isbn_time (isbn13, captured_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 定价规则
CREATE TABLE pricing_rule (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  scope VARCHAR(16) NOT NULL DEFAULT 'global',  -- global/category/isbn
  scope_value VARCHAR(64),
  grade_factors JSON NOT NULL,   -- {"NEW":1.2,"P9":1.0,"P8":0.85,"P7":0.7,"P6":0.5}
  buy_factor DECIMAL(4,2) DEFAULT 0.30,
  floor_price DECIMAL(10,2) DEFAULT 3.00,
  markdown_policy JSON,          -- [{"ageDays":60,"discount":0.9},...]
  rare_onsale_threshold INT DEFAULT 5,
  enabled TINYINT DEFAULT 1,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 供应商 / 收书批次
CREATE TABLE supplier (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(64) NOT NULL, contact VARCHAR(64), remark VARCHAR(255),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP, deleted TINYINT DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE purchase_batch (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  batch_no VARCHAR(32) NOT NULL UNIQUE,       -- PB20260704001
  supplier_id BIGINT,
  total_weight DECIMAL(10,2), expect_qty INT, actual_qty INT DEFAULT 0,
  total_cost DECIMAL(12,2) NOT NULL,
  unit_cost DECIMAL(10,4),                    -- 结批时 = total_cost/actual_qty
  status VARCHAR(16) DEFAULT 'receiving',     -- receiving/closed
  received_at DATETIME,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 图书实例（一书一码）★
CREATE TABLE book_item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_code VARCHAR(24) NOT NULL UNIQUE,      -- TS+yyMMdd+6位流水，Code128
  isbn13 CHAR(13) NOT NULL,
  purchase_batch_id BIGINT,
  condition_grade VARCHAR(8) NOT NULL,        -- NEW/P10/P9/P8/P7/P6
  defect_tags JSON,                           -- ["笔记","水渍"]
  cost_allocated DECIMAL(10,2),
  ref_price DECIMAL(10,2), list_price DECIMAL(10,2),
  status VARCHAR(16) NOT NULL DEFAULT 'INBOUND',
  -- INBOUND待上架/IN_STOCK在库/LOCKED锁定/SOLD已售/RETURN_CHECK退货质检/SCRAP报废
  location_id BIGINT,
  sorter_id BIGINT, inbound_at DATETIME,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_isbn_grade (isbn13, condition_grade),
  KEY idx_status (status), KEY idx_location (location_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 库区库位
CREATE TABLE storage_area (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(16) NOT NULL UNIQUE, name VARCHAR(64),
  type VARCHAR(16) DEFAULT 'SHELF'  -- SHELF/TEMP/AFTER_SALE/SCRAP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE location (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(24) NOT NULL UNIQUE,           -- A01-03-05 区-架-层
  area_id BIGINT NOT NULL, capacity INT DEFAULT 50,
  KEY idx_area (area_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 库存流水
CREATE TABLE stock_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_code VARCHAR(24) NOT NULL,
  action VARCHAR(16) NOT NULL, -- INBOUND/MOVE/LOCK/UNLOCK/OUTBOUND/GAIN/LOSS/RETURN
  from_location_id BIGINT, to_location_id BIGINT,
  operator_id BIGINT, ref_no VARCHAR(64),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_item (item_code), KEY idx_time (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 平台店铺授权（商家自用型应用）
CREATE TABLE channel_shop (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  channel VARCHAR(16) NOT NULL,   -- KONGFZ/PDD/TAOBAO/DOUYIN/DZY_RPA/ZZ_RPA
  shop_name VARCHAR(64),
  app_key VARCHAR(128), app_secret_enc VARCHAR(256),  -- AES加密存储
  access_token_enc VARCHAR(512), refresh_token_enc VARCHAR(512),
  token_expire_at DATETIME,
  enabled TINYINT DEFAULT 1,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 平台商品（★主模型=聚合链接：ISBN+品相 一个链接多库存；高价书用 SINGLE 单册链接）
CREATE TABLE listing (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  mode VARCHAR(8) NOT NULL DEFAULT 'AGGR',    -- AGGR聚合 / SINGLE单册
  isbn13 CHAR(13) NOT NULL,
  condition_grade VARCHAR(8) NOT NULL,
  book_item_id BIGINT,                        -- 仅 SINGLE 模式必填
  channel VARCHAR(16) NOT NULL, shop_id BIGINT NOT NULL,
  channel_item_id VARCHAR(64),
  title VARCHAR(256), price DECIMAL(10,2), images JSON,
  qty INT NOT NULL DEFAULT 0,                 -- AGGR=当前可售数量(同步到平台的值); SINGLE恒为1或0
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  -- DRAFT/PENDING/ON_SALE/SOLD_OUT/OFF_SHELF/FAILED
  fail_reason VARCHAR(255), synced_at DATETIME,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_single (book_item_id, channel, shop_id),         -- SINGLE防重(NULL可重复)
  KEY idx_aggr (channel, shop_id, isbn13, condition_grade),      -- AGGR唯一性在Service层校验
  KEY idx_channel_status (channel, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- 库存分配规则: AGGR 链接出单后，从同 isbn13+condition_grade 且 status=IN_STOCK 的
-- book_item 中按 inbound_at ASC (FIFO) 分配一册锁定，见 03 文档 6.2/6.7。

-- 订单
CREATE TABLE orders (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  channel VARCHAR(16) NOT NULL, shop_id BIGINT,
  channel_order_no VARCHAR(64) NOT NULL,
  buyer_nick VARCHAR(64),
  receiver_enc JSON,              -- 收件人密文(姓名/电话/地址)，PDD侧仅存代理返回的脱敏+密文
  amount DECIMAL(10,2), freight DECIMAL(10,2), platform_fee DECIMAL(10,2),
  status VARCHAR(16) NOT NULL,    -- WAIT_PAY/WAIT_SHIP/SHIPPED/FINISHED/REFUNDING/CLOSED
  paid_at DATETIME, shipped_at DATETIME,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_channel_order (channel, channel_order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE order_item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_id BIGINT NOT NULL, book_item_id BIGINT NOT NULL,
  listing_id BIGINT, price DECIMAL(10,2),
  KEY idx_order (order_id), KEY idx_item (book_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 拣货波次/任务
CREATE TABLE pick_wave (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  wave_no VARCHAR(32) UNIQUE, picker_id BIGINT,
  status VARCHAR(16) DEFAULT 'CREATED', -- CREATED/PICKING/DONE
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pick_task (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  wave_id BIGINT NOT NULL, order_id BIGINT NOT NULL,
  book_item_id BIGINT NOT NULL, location_id BIGINT,
  seq INT,                        -- 按库位路径排序
  status VARCHAR(16) DEFAULT 'PENDING', -- PENDING/PICKED/LACK
  KEY idx_wave (wave_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 发货/售后
CREATE TABLE shipment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_id BIGINT NOT NULL, carrier VARCHAR(32), tracking_no VARCHAR(64),
  weight DECIMAL(8,3), ship_cost DECIMAL(10,2), pack_cost DECIMAL(10,2),
  shipped_at DATETIME
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE after_sale (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_id BIGINT NOT NULL, type VARCHAR(16), -- REFUND/RETURN
  reason VARCHAR(255), recheck_result VARCHAR(16), -- RESALE/SCRAP
  status VARCHAR(16) DEFAULT 'PENDING',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 系统
CREATE TABLE sys_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(32) UNIQUE NOT NULL, password_hash VARCHAR(128),
  real_name VARCHAR(32), role_codes VARCHAR(128), -- ADMIN,SORTER,PICKER,LISTER,FINANCE
  enabled TINYINT DEFAULT 1,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE operation_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT, module VARCHAR(32), action VARCHAR(32),
  detail JSON, created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_time (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sys_config (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  cfg_key VARCHAR(64) UNIQUE, cfg_value TEXT, remark VARCHAR(255)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
