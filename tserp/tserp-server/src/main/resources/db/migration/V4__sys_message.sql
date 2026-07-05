-- 消息中心（PRD 3.6：高价书提醒、缺书异常、授权过期、API 失败告警）
CREATE TABLE sys_message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(128) NOT NULL,
  detail VARCHAR(1024),
  level VARCHAR(16) NOT NULL DEFAULT 'WARN',   -- INFO/WARN/ERROR
  read_flag TINYINT NOT NULL DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_read_time (read_flag, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
