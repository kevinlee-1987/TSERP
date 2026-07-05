# TSERP 待办清单

> 更新于 2026-07-06。任务编号对应 `05-任务拆解与实施计划.md`。
> **总状态**：P0 全链路闭环；E 技术债纯开发项全部完成；孔网价格库冷启动全链路打通；PDA UI 改造完成。
> 三个 PR 待 review/合并：**#1 `feat/e-tech-debt`**（E技术债5项）、**#2 `feat/pda-ui`**（PDA UI）、**#3 `feat/kongfz-spider`**（孔网价格库）。
> 剩余：外部依赖（平台 key / 真店铺联调）、业务待确认（TODO(BIZ)）、少量收尾。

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
- [ ] **ISBN 主表（第0步，待你搞源）**：推荐 多抓鱼可回收清单(最精准) / Open Library(免费但中文弱) / 商业数据集 / 豆瓣dump(灰)。灌进来即自动爬。
- [ ] **价格准度优化**：孔网 ISBN 直搜有噪声（多版本），改「完全匹配/图书条目」页 + 去离群，治红楼梦 median 偏低。
- [ ] **规模策略**：真"全"几十万~百万级插件按周~月；正解=第三方批量数据打底(`third-party`通道)+插件增量保鲜。3台**不同IP**并行 OK。

## B. 等平台 key 的任务（Mock 框架已就位，实现类即插即换）

- [ ] **T5.1 PddAdapter + tserp-pdd-proxy**：拼多多自用型应用；敏感解密仅在拼多多云 proxy（主库不落明文收件人，mTLS）
- [ ] **T5.2 TaobaoAdapter / DouyinAdapter**：淘宝(TOP协议/菜鸟面单)、抖店自用型应用
- [ ] **T5.3 DZY/ZZ RPA 半自动通道**：任务单导出 + 回填接口（publish 返回 PENDING_MANUAL 已约定）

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
- [ ] **打回/报废台账**：分拣决策 REJECT/SCRAP 目前只记日志不建台账
- [ ] **盘点体系 + DDL 缺口**：缺 `stocktake_plan`；跨 4 层子系统（DDL/后端/PDA/Web），且需定盘点方式(全盘/循环/抽盘)、盘盈亏处理、冻结策略。**已约定压后做**。
- [ ] **发货回传失败补传**：当前失败只告警，人工补传机制待定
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
- [ ] **PDA 汉印蓝牙打印**：`PrinterManager` 仍为日志桩，需接汉印 SDK（暂无打印机；测试期用「屏幕扫条码 + Web端打印」替代）
- [ ] **Web 端标签补打页**（40×30mm 热敏）：入库列表一键打 Code128 标签，浏览器渲染→window.print()。※待做
- [ ] **element-plus 全量→按需**（unplugin）：更深一步 chunk 优化
- [ ] **03 文档第 8 节 P0 验收项逐条复核**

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
