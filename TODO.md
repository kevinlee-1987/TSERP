# TSERP 待办清单

> 更新于 2026-07-09。任务编号对应 `05-任务拆解与实施计划.md`。
> **总状态**：P0 全链路闭环并逐条复核通过；E 技术债纯开发项全部完成；孔网价格库冷启动全链路打通；PDA UI 改造完成；**1688 自研平台（订单+商品全字段发布编辑器）已通**；书目补全（OL+孔网详情）+ 书目中心孔网价/筛选/封面 已上；PDA 实拍拍照上传 + 收书 401/自动同步 已修。
> 分支：**PR #1~#4 已于 2026-07-09 全部合入 `main`**（#4 `feat/acquisition-scan` 为全集，合入后 #1/#2/#3 自动标记 MERGED）。本地已清理 feature 分支，**后续开发从 `main` 拉新分支**。
> 剩余：外部依赖（平台 key / 真店铺联调 / 打印机 / 1688 资质）、业务待确认（TODO(BIZ)）、少量收尾。

## 0. 本轮新增（2026-07-07~08，均已实现，在 `feat/acquisition-scan` 分支）

- [x] **1688 自研平台适配（订单+商品）**：`Alibaba1688Adapter`/`Ali1688OrderClient`（HMAC-SHA1 签名，永久 token，无 OAuth）。订单拉取 `getSellerOrderList`（19位单号 idOfStr 解析，实拉 101 单）、发货 `OpDeliverySendOrder.offline`（62 承运商已验只读）、商品全字段发布 `alibaba.new.product.add`（getSchema 驱动 catProp）。真机验证止于账号资质=链路正确。
- [x] **1688 发布编辑器 + ERP 字段全字段映射**：`Publish1688Drawer.vue`（上架工作台弹出）+ `Ali1688PublishForm`/`Ali1688PublishService` + `BookCatPropMapper`（label→书目字段）+ `channel_publish_config`(V8，per-ISBN 记类目/改动)。类目手选+按 ISBN 记住，固定字段隐藏。
- [x] **孔网详情页补书目**：插件抓 `book.kongfz.com` 详情页 作者/出版社/出版时间/装帧/开本（列表页只有营销标题，故书名不抓）。
- [x] **Open Library 书目元数据补全**：`enrichFromOpenLibrary`（BATCH，hasCjk 过滤，OL 87% 拼音只写 CJK 字段），补 ~4.7万中文书名 + ~9.7万封面。
- [x] **书目中心增强**：孔网价列（min/median/max/在售/采集时间，`PriceSnapshotMapper.latestByIsbns`）+ 补全状态筛选（已补全/待补全）+ 封面鼠标悬停放大（el-popover hover）。
- [x] **PDA 实拍拍照上传**：扫 itemCode → 拍照 → 传 `book_item`（一书一拍）；`PdaImageController /item/photos`。AGGR 主图=标准封面+品相文字，实拍绑 book_item。
- [x] **PDA 收书 401 兜底 + 进页自动同步**：`UnauthorizedInterceptor`（任一 401→清会话，MainActivity 观察 token 空→跳登录）；收书页进页在线自动增量同步。解决「书目中心有价但 PDA 扫收书没价」（离线索引未同步 + token 失效）。
- [x] **孔网插件掉线自动暂停**（v1.0.2）：识别登录/人机验证墙 → 自动停 + 扩展图标红「停」角标 + 醒目日志，避免账号掉线后静默空跑。
- [x] **价格去离群**：`PriceServiceImpl.ingest` IQR（Tukey hinges，保留 `[Q1-1.5·IQR, Q3+1.5·IQR]`），剔破损/残本/复印低价 + 套装/收藏高价，稳住 median/区间；样本<5 或 IQR=0 不动；在售家数报原始条数。12 单测过。
- [x] **Web 端标签补打页**（40×30mm 热敏 Code128）：`views/label`，扫/输 itemCode 或按 ISBN+品相批量 → 预览 → 打印（jsbarcode，打印区 Teleport 到 body 避免空白页）。
- [x] **前端 icons 按需**：`layout` 的 `import * as Icons`（全部 ~1500 图标）改显式引 15 个 + 单独拆块，icons chunk 170KB→32KB。
- [x] **P0 验收（03文档§8）逐条复核通过**：①scan 非阻塞冷路径 ②item_code Redis原子发号+UNIQUE ③防超卖 Redisson锁+FIFO条件更新+REFUNDING异常队列 ④价格源熔断降级快照 ⑤Flyway V1–V8 + Knife4j。相关 36 单测过。
- [x] **P0 压测脚本 `tools/loadtest_p0.py`（2026-07-08）**：实测 ①scan 缓存命中 p95=41ms(≤300)、冷查询 p95=27ms(≤2000)；②20并发×5轮×100/段=10000 发号 0 重复。①②不再是「机制已核」，有真实数据。

## A. 需要 Kevin 配合的任务（P0 孔网通道）

- [x] **T1.2b 孔网抓价（改浏览器插件方案，PR#3）**：`tserp-kongfz-ext`(MV3) 真实会话抓价，比 headless 稳/不易封。
      后端队列拉取 `/api/open/spider/next` + 回填 `/report`(X-Spider-Secret 验签)；`PriceService.ingest` 算 min/median/max 落 `price_snapshot`。真机验证红楼梦/三体已抓到真实孔网价。
- [ ] **T3.5 KongfzRpaAdapter**：孔网批量上传 Excel 生成、RPA 改价/下架、订单 CSV 定时导出解析、
      channel_item_id 回填、安全库存 qty-1 同步。※ 需登录真实孔网店铺联调。

## A2. 孔网价格库冷启动（PR#3，全链路已通）

全链路：`拿ISBN清单 → tools/extract-isbn.py 清洗 → 书目页大文件导入 → book_catalog → 每日预抓Job(缺价/过期才入队) → 插件抓孔网 → 回填快照 → 分拣扫码即有价`

- [x] 浏览器插件 + 后端队列/回填接口 + `PriceService.ingest`
- [x] 每日全书目预抓 `PriceRefreshJob.enrichDaily`（缺价/过期>refresh-days 才入队，凌晨2点 cron；开关 `price-source.crawler.enabled`/`enrich.refresh-days`）
- [x] ISBN 批量导入：`/catalog/import`(分块粘贴) + `/catalog/import-file`(服务端流式,几百万级,2500行/0.46s)
- [x] `tools/extract-isbn.py` 任意 dump→合法 ISBN-13 清单
- [x] `tools/extract-openlibrary-isbn.py` Open Library editions dump 流式抽中文书 ISBN（只取 isbn_13/isbn_10 字段，9787 过滤 + 校验位重算）
- [x] **ISBN 主表（第0步）— OL 直接灌**：
      - Open Library `editions` dump（11.63GB gz，2026-06-30 版）→ **50.6 万唯一 9787 中文书 ISBN**，产出 `E:/tserp-data/isbn-cn-9787.txt`(7.3M)；原始 dump 留 `E:/tserp-data/ol_dump_editions.txt.gz` 供刷新。
      - **决定（改）：直接灌 book_catalog，不等多抓鱼**。理由见 A3——孔网每日爬价本身就是「是否在流通」的过滤器，OL 噪声(外版/学术/绝版)孔网搜不到会自然沉底，不必先过滤。50 万按 QPS≤0.5 单插件跑一轮≈11天(规模策略照旧，多IP并行/第三方打底)。
      - **已执行（2026-07-06）**：`import-file` 上传 `isbn-cn-9787.txt` → created 506486 / duplicated 6 / invalid 0，42s。book_catalog 现 506491 normal(source=import, title 占位「待补全」)。今晚 2 点 `PriceRefreshJob.enrichDaily` 起爬。
      - 坑：mingw curl 上传 multipart 要用 Windows 路径 `E:/...`（`/e/...` 会 HTTP 000 打不开文件）。
- [ ] **扩充 ISBN 源：读秀(Anna's Archive) — 搁置，等现有 50 万爬完再评估**（2026-07-06 决定）。
      - 侦察结论（免重查）：读秀元数据在 AA 的 **AAC dump**（line-delimited JSON + zstd，**同 OL 形状**，`extract-openlibrary-isbn.py` 改几行即可抽 isbn13+9787 过滤）；中文覆盖免费里最强(几百万中文书)。
      - 门槛：**只走 BitTorrent 种子**（无直接 HTTP）；本机没装种子客户端（建议 aria2c，单文件支持磁力）；来源灰(只抽 ISBN 号事实数据)；要下的是「读秀 records 元数据种子」(几~低十几 GB)，**不是** 265TB 扫描书文件。
      - 不急原因：50 万已 > 孔网插件≈11天爬量，读秀是叠加非替换，只会拉长 backlog。真要更全中文覆盖再启。
- [ ] **免费 ISBN 源备忘**：Wikidata(P212，干净合法但量小) / Google Books API(按 ISBN 查、补全用非枚举) / 聚合数据 JuheClient(项目已有 Mock，补全用)。
- [~] **价格准度优化**：**去离群已做**（`ingest` IQR，见 §0）。剩「完全匹配/图书条目」页——ISBN 直搜已较精确、median 偏低核心已被去离群解决，改页需对孔网活体调试，风险高于收益，列为可选后续。
- [ ] **规模策略**：真"全"几十万~百万级插件按周~月；正解=第三方批量数据打底(`third-party`通道)+插件增量保鲜。3台**不同IP**并行 OK。

## A3. 多抓鱼精准 ISBN 源（已侦察，暂放弃）

> **决定（2026-07-06）：暂不做。** 侦察结论 + 边际价值判断如下，若日后要「回收价需求信号」再重启（届时应作为**价格源**接 PriceSourceProvider，而非 ISBN 源）。

侦察结论（`tools/` 无产物，纯 recon）：
- 纯 SPA，书目全走 `/api/*`(`search/book`/`books/{id}`/`book-categories`/`book-feeds`)，响应含 `isbn`。
- **API 全带签名鉴权**（`x-security-key`/`x-request-token`/`sign`/`x-timestamp`/`x-device-id`…）→ 裸 Python curl 全「请求受限」。Python 限速爬这条**废**（除非逆向签名，脆/对抗 ToS）。
- **搜索/系统浏览要登录**（微信扫码）；匿名只见首页精选 feed，非全量。多抓鱼是「ISBN 进→单本出」的**检索助手**，catalog 非为枚举设计。
- 拿全量 ISBN 只有：A 登录后按分类枚举（重/最对抗 ToS）；B 用 OL 50 万反查过滤（50 万签名请求 QPS≤0.5≈11天）。

放弃理由：在「只当 ISBN 源」范围下边际价值薄——孔网每日爬价已是「在流通」过滤器，且我们反正爬孔网；多抓鱼独有价值(回收价/售价)被排除在范围外。成本(11天+登录会话+封号/ToS 风险)不划算。

## A4. 收书现场评估（离线）+ 收书台账（已设计，待开工）

> 决定（2026-07-06）：**离线查 + 复用 PDA app + 要台账**。核心引擎 `PricingEngine`（BUY/REJECT/RARE/MANUAL + buyPrice）**已存在**，本 feature = 把评估搬到「买书之前」，只评估不入库 + 现场离线 + 留台账。依赖孔网价爬到位（A2）。

- [x] **后端全套（2026-07-06，实测通过）**：新 `com.tserp.acquisition` 模块 + Flyway V5 `acquisition_scan` 表。
      - `GET /api/pda/acquisition/index?since=<epochMs>&limit=` 离线索引增量（每 isbn 最新快照 join 书目+在库数，游标分页，since=0 全量）；
      - `GET /api/pda/acquisition/rules` 下发定价规则（复用 `PricingRuleService.list()`，PDA 按此+现场品相本地算 收/不收/建议价）；
      - `POST /api/pda/acquisition/log` 台账批量上传（每条 requestId 唯一 `INSERT IGNORE` 幂等，收/不收都记，buyerId 取登录态）；
      - `GET /api/admin/acquisition/ledger` 台账分页（join 书名+收书员）。单测 2/2 过，Knife4j 可见。
- [x] **PDA「收书」模式（2026-07-06，APK 构建通过）**：`ui/acquisition` + `data/acquisition`。
      - `AcqEvaluator` 移植后端 PricingEngine 判定公式(matchRule/品相系数/优先级)到 Kotlin，全程离线算 收/不收/建议价；
      - Room v2 新增 `acq_index`(离线索引)+`acq_rule`(规则缓存) + Migration 1→2；`AcquisitionRepository.sync()` 按 `capturedAtMillis` 游标增量拉 `/index`+`/rules`；
      - 收书屏:扫 ISBN→本地查→建议横幅(绿收/红不收/金RARE/灰人工)+震动 + 选品相实时重算 + 实际价可改 + 库存重复囤提醒 + 收/不收记录经离线队列传 `/log`(复用 OfflineQueue，网络恢复自动上传)；
      - 首页磁贴「收书」+ 导航路由已接。后端 `AcquisitionIndexRow` 加 `capturedAtMillis`(UNIX_TIMESTAMP)供端上游标。
- [x] **Web 端收书台账页（2026-07-06）**：`views/acquisition` + `api/acquisition.ts`，分页表格(按 ISBN/决定过滤)，路由「收书台账」接 `/api/admin/acquisition/ledger`。vue-tsc 通过。
- [x] **模拟器真机验收（2026-07-06，tserp_pda）**：全链路实跑通过——同步书库 0→7、扫码本地查「三体」、公式算价(九品12.9/全新15.48)、收→离线队列→wifi重连自动上传→后端台账入账(设备 sdk_gphone64_x86_64，requestId 幂等)。
- [x] **401 兜底 + 进页自动同步（2026-07-08）**：旧 token 失效不再静默「同步失败」，改自动清会话跳登录；收书页进页在线自动增量同步，解决「书目中心有价、PDA 扫收书没价」（本质=离线索引未同步）。见 §0。
- [x] **PDA 后台定时同步（2026-07-08）**：`AcqSyncWorker`(WorkManager，Hilt EntryPoint 取仓库免 HiltWorker 样板)——**每日增量 + 每周全量**(`sync(full)` 游标从0重拉刷价)，联网约束、未登录跳过、失败指数退避。`TserpApp.onCreate` 去重登记。配合进页自动同步，书库基本免手动。
- [x] **商米装机验证（2026-07-09）**：main 构建 APK 装商米 L2s；两周期任务登记 ENQUEUED(约束/退避与代码一致)；WorkManager DB 证实 daily/weekly 均已自然成功执行一轮(period_count=1，07-08 17:29)；收书进页同步实测通(TCP 抓包+本地书库 962 本)。※坑：①防火墙 java.exe 规则只放行 FinalShell JRE，Adoptium JDK17 跑的后端真机连不上——已加「TSERP backend 8080」入站规则(Private)；②`cmd jobscheduler run -f` 对 WM 周期任务只触发重排不执行 doWork(周期未到)，验证执行要看 workdb 的 period_count。
- [ ] **TODO(BIZ)**：① `PricingRule` 数值(收购系数/保底/品相系数/RARE阈值)=「有没有价值」政策本身(现全局默认 buyFactor0.3/保底3)；② 「实际收购价」字段已建，PDA 录入交互待定；③ 防重复囤「在库同书数」已进 index（best-effort，同步时快照）。

## B. 等平台 key 的任务（Mock 框架已就位，实现类即插即换）

- [x] **1688 自研平台（订单+商品全字段发布编辑器）**：已通，见 §0。是首个接通的真实平台（自用应用=永久 token，可拿本店订单）。
- [ ] **T5.1 PddAdapter + tserp-pdd-proxy**：拼多多自用型应用；敏感解密仅在拼多多云 proxy（主库不落明文收件人，mTLS）
- [ ] **T5.2 TaobaoAdapter / DouyinAdapter**：淘宝(TOP协议/菜鸟面单)、抖店自用型应用
- [ ] **T5.3 DZY/ZZ RPA 半自动通道**：任务单导出 + 回填接口（publish 返回 PENDING_MANUAL 已约定）

## B2. 电商对接中台（T6.x，依据 06 文档，纯内部起步无平台依赖）

- [x] **T6.1 适配器抽象重构（2026-07-08）**：胖 `ChannelAdapter` 拆成 5 能力接口（`ProductAdapter`/`StockAdapter`/`OrderAdapter`/`LogisticsAdapter`/`AfterSaleAdapter`）+ `ChannelCapabilities` 能力声明 + `ChannelAuthAdapter`（授权刷新，独立于业务能力）。`ChannelGateway` 升级为「渠道×能力」路由（`product/stock/order/logistics/supports/refreshToken`），无该能力抛错而非假装成功。`MockChannelAdapter` 声明全能力铺底、`Alibaba1688Adapter` 声明 PRODUCT/STOCK/ORDER/LOGISTICS（无售后）。调用方（ListingService/OrderPullJob/ShippingService/ShopService）全迁移；旧胖接口删除。`ChannelGatewayTest` + 全量 115 单测过。
- [x] **T6.2 Canonical 模型 + 敏感网关（2026-07-09）**：Flyway V10 新增 `order_recipient`/`logistics_order`/`after_sale_order` 三张 canonical 表。
      - **敏感数据网关**：`RecipientGateway`(接口)+`RecipientGatewayImpl`，收件人明文唯一进出口 `store`(封装入库)/`masked`(脱敏视图)/`forShipping`(打单唯一还原口)。可插拔 `RecipientCryptoProvider`：`SelfRecipientProvider`(AES 本地可解，淘系/抖店/1688 等给明文的平台)、`PddProxyRecipientProvider`(拼多多密文透传，主库不落明文/不可本地解密，`open` 明确抛错待 T6.3 接代理——honor 硬约束6)。主库只落密文/隐私号。
      - **canonical 服务**：`LogisticsOrderService.onShipped`(发货即建 SHIPPED，按 order_id 幂等 upsert)、`AfterSaleOrderService.ingest`(DTO→表映射+按平台单号回查 order_id，(channel,channel_as_no) 幂等)。
      - **接线**：OrderService.ingest→网关 store 收件人；ShippingService.ship→建物流单；OrderPullJob 加售后拉取兜底；OpenCallbackController 加 `/{channel}/after-sale` 回调；ChannelGateway 补 `afterSale` 能力路由入口。
      - **Admin 只读**：`/api/admin/order/{id}/recipient`(仅脱敏永不返明文)、`/api/admin/after-sale-order/page`、`/api/admin/logistics/page`。
      - **验收**：13 新单测(网关 SELF往返/掩码/PDD不可解、售后幂等映射、物流 upsert) + 全量 128 单测过；运行时实测 V10 迁移干净应用、售后回调端到端(验签→ingest→未知订单兜底→幂等重放 status 覆盖→坏签 403 不落库)、Knife4j 4 新接口可见。※坑：mapper 必须在 `*.mapper` 包(@MapperScan `com.tserp.**.mapper`)，放 `oms.recipient` 会 bean 找不到启动失败——已移到 `oms.mapper`。
      - **TODO(T6.3)**：拼多多云 `tserp-pdd-proxy` 真实部署(mTLS)落地 `PddProxyRecipientProvider.open` 远端解密；退货售后入库联动一书一码(回 book_item+stock_log+防超卖补货)；物流轨迹推进(IN_TRANSIT/SIGNED via queryTrace)。
- [x] **T6.3 打通一个平台全链路（Mock-first，2026-07-09）**：canonical 售后闭环补齐——原缺口「退货入库联动一书一码」落地。
      - **共用退货入库原语** `ReturnInboundService`：`receiveReturn`(订单各册 SOLD→RETURN_CHECK + RETURN 流水，缺册宽容)、`recheck`(resale RETURN_CHECK→INBOUND 可降档自动补货 / scrap SCRAP+LOSS)。手工售后(`ShippingService`)与平台售后(`AfterSaleOrderService`)**共用同一原语**，两入口对 book_item 状态迁移/stock_log 完全一致(消除重复)。
      - **平台售后处理** `AfterSaleOrderService.agree/reject/recheck`：agree(PENDING→AGREED，退货类型联动退货入库，REFUND_ONLY 不动库存)+回传平台(`AfterSaleAdapter.agree`)；reject(→REJECTED+回传)；recheck(AGREED→CLOSED+质检)。ChannelGateway 无售后能力则跳过回传不阻断本地。Admin 3 动作接口(agree/reject/recheck)。
      - **全环节现状**：上架(ListingService.publish)→订单回调(OrderService.ingest 锁册)→防超卖下架(syncChannels 售罄 offShelf/补货恢复、onSingleSold 跨渠道下架)→发货回传(ship→logistics_order+pushShipment+失败补传)→**售后入库(本次补齐)** 全通。
      - **验收**：13 新单测(ReturnInboundService 收货/质检/缺册/非法品相/状态不符 + AfterSaleOrderService agree/reject/recheck 及守卫) + 全量 141 过；运行时实测完整售后闭环——播种 SOLD 册+订单+PENDING 售后 → agree(册 SOLD→RETURN_CHECK、售后 AGREED、stock_log RETURN) → recheck resale(册 RETURN_CHECK→INBOUND 且品相 P8→P7、售后 CLOSED)。
      - **仍待（外部依赖）**：真拼多多 key + `tserp-pdd-proxy` 云部署(mTLS) 后把 Mock 换真适配器联调；物流轨迹推进(queryTrace)。
- [ ] **T6.4 逐平台横向扩** / **T6.5 多平台对账报表**。

## C. 真实服务接入替换点（key/凭证到位即切配置）

| 抽象接口 | 当前实现 | 待接入 | 配置项 |
|---|---|---|---|
| `JuheClient` | Mock(3本样书) | 聚合数据 ISBN API | `tserp.juhe.mock=false` |
| `PriceSourceProvider` | Mock(散列伪价格)；**孔网价已由插件回填** | 第三方批量数据打底(幂简/探数等) | `tserp.price-source.third-party.mock=false` |
| `FileStorage` | 本地磁盘 `./data/files` | 阿里云 OSS | `tserp.storage.*` |
| `ImageProcessor` | Java 白底 800 方图 | 云图像 API | 新实现类替换 |
| `LlmClient` | Mock 模板文案 | Claude / 通义 | `tserp.llm.provider` |
| `ChannelAdapter`×6 | Mock 全渠道留痕 | 见 A/B 节 | ChannelGateway 注册表 |
| `WaybillProvider` | 手录单号 | 快递鸟/菜鸟/拼多多电子面单 | 新实现类替换 |
| 回调验签 | 共享密钥 | 各平台真实验签规则 | 随适配器实现 |

## D. 业务待确认（代码中标 TODO(BIZ)）

- [ ] **多品订单拆单**：`ChannelOrderDTO` 当前单品订单；一单多册如何拆分待确认
- [x] **打回/报废台账（2026-07-08）**：分拣 decision≠IN 不产码但入 `reject_log`(V9，request_id 幂等)；`RejectLogService` + Admin `/api/admin/reject/ledger` 分页(join 书名/分拣员)。TODO(BIZ)：报废称斤计重/打回退供金额结算维度待确认，现先留决策台账。
- [ ] **盘点体系 + DDL 缺口**：缺 `stocktake_plan`；跨 4 层子系统（DDL/后端/PDA/Web），且需定盘点方式(全盘/循环/抽盘)、盘盈亏处理、冻结策略。**已约定压后做**。
- [x] **发货回传失败补传（2026-07-08）**：pushShipment 失败落 `shipment_callback`(V9) → `ShipmentCallbackJob` 定时指数退避重试(5→10→20→40min)，5 次耗尽转 FAILED 告警；Admin `/api/admin/shipment-callback` 查看 + 人工补传。走 `ChannelGateway.logistics` 能力路由。
- [ ] **书目类目字段**：book_catalog 无分类 → 定价 category 规则、利润 category 维度不可用；需确认类目体系后加字段+迁移

## E. 技术债与优化

- [x] **用户/角色管理 + 细粒度按钮权限**（PR#1）：`AdminUserController` CRUD(末位管理员保护) + `RolePermissions` 权限码 + 前端 `v-perm`。※各角色权限矩阵留 TODO(BIZ)
- [x] **采购收书前端页**（PR#1）：`views/purchase` 收书批次+供应商 CRUD
- [x] **工作台 dashboard 真实统计**（PR#1）：`DashboardService` 经 BookItem/Order Service 计数
- [x] **高价书 RARE 进消息中心**（PR#1）：`ScanService` 判 RARE 经 `MessageService.publishDeduped` 写消息(24h去重)
- [x] **库存聚合内存分组 → SQL GROUP BY**（PR#1）
- [x] **报表 paid_at 兜底口径**（PR#1）：`COALESCE(paid_at, created_at)`
- [x] **前端 chunk>500KB**（PR#1）：echarts 按需(1.13MB→555KB) + manualChunks
- [x] **PDA UI 改造为成熟 ERP 手持机风格**（PR#2）：统一顶栏/语义色/图标磁贴/卡片；修品相暗字、键盘重影、扫码双触发
- [ ] **PDA 汉印蓝牙打印**：`PrinterManager` 仍为日志桩，需接汉印 SDK（暂无打印机；测试期用「屏幕扫条码 + Web端标签补打页」替代）
- [x] **Web 端标签补打页**（40×30mm 热敏）：`views/label`，扫/输 itemCode 或按 ISBN+品相批量 → Code128 预览 → window.print()。见 §0。
- [x] **前端 icons 按需**：`layout` `import * as Icons` 改显式 15 个 + 拆块，170KB→32KB。见 §0。
- [~] **element-plus 全量→按需（unplugin）— 结论：走不通，已回退**。两硬伤：① `element-plus/es` barrel 在本项目 Rollup 下不 tree-shake（未用组件照进包，JS 不降）；② Components resolver 把 el-table 插槽 `row` 打成严格 `DefaultRow`，十几处 `fn(row)` 类型报错。**勿再重试**；真正的 chunk win 已由 icons 按需拿下。
- [x] **03 文档第 8 节 P0 验收项逐条复核（2026-07-08）**：5 项全过，见 §0。（①延时/②并发未跑正式压测，机制已核）

## 运行速查

```bash
docker compose up -d mysql redis          # Redis 宿主端口 6382；MySQL 3306
cd tserp && mvn spring-boot:run -pl tserp-server   # mvn: C:\Users\JAN\tools\apache-maven-3.9.9\bin\mvn.cmd
                                          # application.yml 已配 crawler.enabled=true（队列交插件）
cd tserp-admin && pnpm dev                # http://localhost:5173
# PDA: gradle 见 memory(缓存路径)；商米 L2s adb install；登录页服务器地址填 PC 局域网 IP:8080
# 孔网插件: chrome://extensions 加载 tserp-kongfz-ext；配后端地址+密钥(mock-spider-secret)→开始
# 停机: 停 8080 进程 + docker compose stop mysql redis
# 登录 admin/admin123; Knife4j http://localhost:8080/doc.html
```
