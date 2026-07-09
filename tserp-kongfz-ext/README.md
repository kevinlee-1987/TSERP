# TSERP 孔网抓价插件（T1.2b）

从孔夫子旧书网抓取指定 ISBN 的在售价格分布，回填 TSERP 价格快照。用**真实浏览器会话**抓取（比服务端 headless 更稳、不易被封），低频限速。

## 工作原理
1. 后端定价时缺快照的 ISBN 进入抓取队列（`PriceFetchQueue`）。
2. 插件轮询 `GET /api/open/spider/next` 拉取待抓 ISBN。
3. 逐个开**后台标签**打开孔网搜索页 → 抓 `.info-top` 的品相+价格（限速，默认每个间隔 2.5s）。
4. `POST /api/open/spider/report` 回填 → 服务端算 最低/中位/最高 存 `price_snapshot`。

## 安装
1. Chrome → `chrome://extensions/` → 右上角打开「开发者模式」。
2. 点「加载已解压的扩展程序」→ 选本目录 `tserp-kongfz-ext`。
3. 固定到工具栏，点图标打开配置弹窗。

## 配置（弹窗）
- **后端地址**：如 `http://192.168.31.10:8080`（电脑局域网 IP + 端口）。
- **共享密钥**：与后端 `tserp.spider.secret` 一致（默认 `mock-spider-secret`，生产改掉）。
- **每批个数 / 间隔**：默认 5 个 / 2500ms（QPS≤0.5）。
- 点「保存配置」→「开始」（每分钟自动一批），或「抓一批」手动跑一次。

## 后端开关
启用插件消费队列时，在后端配置：
```yaml
tserp:
  price-source:
    crawler:
      enabled: true      # 停用进程内 Mock 消费，队列交给插件
  spider:
    secret: 你的密钥
```
不配则默认 `false`（进程内 Mock 消费，开发用）。

## 合规
仅抓取需定价的 ISBN、低频限速，请遵守孔网使用条款；封号风险自担。

## 已知限制（可后续优化）
- ISBN 直搜结果有噪声（含其它版本/无关书），min/max 可能有离群值；中位价大体可用。
- 更准的做法：改用孔网「完全匹配/图书条目」页 + 去离群百分位。
