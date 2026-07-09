-- 收书现场评估台账（A4）：收书人员现场扫码的判断与实际收购记录。
-- PDA 离线队列上传，request_id 唯一保证幂等（离线重放不重复入账）。收/不收都记。
CREATE TABLE acquisition_scan (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  request_id VARCHAR(64) NOT NULL UNIQUE,        -- 幂等键（每次扫码一个，离线重放去重）
  isbn13 CHAR(13) NOT NULL,
  buyer_id BIGINT NOT NULL,                       -- 收书员 sys_user.id
  grade VARCHAR(8),                               -- 现场品相 NEW/P10/P9/P8/P7/P6
  suggestion VARCHAR(16),                         -- 系统建议 BUY/REJECT/RARE/MANUAL
  suggest_buy_price DECIMAL(10,2),                -- 系统建议收购价
  actual_buy_price DECIMAL(10,2),                 -- 实际收购价（砍价后；不收为 NULL）
  decision VARCHAR(16) NOT NULL,                  -- 收书员决定 TAKEN收/SKIPPED不收
  ref_price DECIMAL(10,2),                        -- 扫描时参考售价快照
  median_price DECIMAL(10,2),                     -- 扫描时孔网中位价快照
  device VARCHAR(64),
  scanned_at DATETIME,                            -- 现场扫描时间（设备本地）
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,  -- 服务端入账时间
  KEY idx_isbn (isbn13),
  KEY idx_buyer_time (buyer_id, scanned_at),
  KEY idx_decision (decision)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
