# TSERP 待办清单

> 更新于 2026-07-05。任务编号对应 `05-任务拆解与实施计划.md`（已完成 20/22）。
> 当前状态：P0 全链路（扫码→定价→入库→上架→防超卖→拣货→发货→售后→报表）已闭环，
> 89 个单测全过；剩余工作全部依赖外部条件（Kevin 配合 / 平台 key / 业务确认）。

## A. 需要 Kevin 配合的任务（P0 孔网通道）

- [ ] **T1.2b 自建爬虫 tserp-spider**：Playwright 抓孔网搜索页价格分布，QPS≤0.5 限速+熔断。
      ※ 需真机验证反爬情况，人工配合调试。后端 `PriceSourceProvider` 链已就位，爬虫结果直接写 price_snapshot。
- [ ] **T3.5 KongfzRpaAdapter**：孔网批量上传 Excel 生成、RPA 改价/下架、订单 CSV 定时导出解析、
      channel_item_id 回填、安全库存 qty-1 同步。※ 需登录真实孔网店铺联调。

## B. 等平台 key 的任务（Mock 框架已就位，实现类即插即换）

- [ ] **T5.1 PddAdapter + tserp-pdd-proxy**：拼多多自用型应用；敏感解密仅在拼多多云 proxy（主库不落明文收件人，mTLS）
- [ ] **T5.2 TaobaoAdapter / DouyinAdapter**：淘宝(TOP协议/菜鸟面单)、抖店自用型应用
- [ ] **T5.3 DZY/ZZ RPA 半自动通道**：任务单导出 + 回填接口（publish 返回 PENDING_MANUAL 已约定）

## C. 真实服务接入替换点（key/凭证到位即切配置）

| 抽象接口 | 当前实现 | 待接入 | 配置项 |
|---|---|---|---|
| `JuheClient` | Mock(3本样书) | 聚合数据 ISBN API | `tserp.juhe.mock=false` |
| `PriceSourceProvider` | Mock(散列伪价格) | 第三方孔网数据服务(幂简/探数等选型) | `tserp.price-source.third-party.mock=false` |
| `FileStorage` | 本地磁盘 `./data/files` | 阿里云 OSS | `tserp.storage.*` |
| `ImageProcessor` | Java 白底 800 方图 | 云图像 API(矫正/抠图/增强/品相角标) | 新实现类替换 |
| `LlmClient` | Mock 模板文案 | Claude / 通义（key 走 `TSERP_LLM_API_KEY`） | `tserp.llm.provider` |
| `ChannelAdapter`×6 | Mock 全渠道留痕 | 见 A/B 节 | ChannelGateway 注册表 |
| `WaybillProvider` | 手录单号 | 快递鸟/菜鸟/拼多多电子面单 | 新实现类替换 |
| 回调验签 | 共享密钥 `X-Callback-Sign` | 各平台真实验签规则 | 随适配器实现 |

## D. 业务待确认（代码中标 TODO(BIZ)）

- [ ] **多品订单拆单**：`ChannelOrderDTO` 当前单品订单；一单多册如何拆分待确认
- [ ] **打回/报废台账**：分拣决策 REJECT/SCRAP 目前只记日志不建台账（退给供货方记录、称斤重量与回收价）
- [ ] **盘点体系 + DDL 缺口**：03 文档第 4 节 DDL 缺盘点计划表（`stocktake_plan`）；
      T4.3 拣货缺书目前落「告警+订单挂起」，正式盘点任务待建表后实现（PDA 盘点入口也待此）
- [ ] **发货回传失败补传**：当前失败只告警，人工补传机制待定
- [ ] **书目类目字段**：book_catalog 无分类 → 定价 category 规则、利润 category 维度均不可用；
      需确认类目体系（自定义 or 中图法）后加字段+迁移

## E. 技术债与优化

- [ ] PDA 真机联调：汉印蓝牙打印 SDK（`PrinterManager` 为日志桩）、商米 L2s 广播模式实测、断网重放真机验证
- [x] 用户/角色管理页（A2 system 清单项）：后端 `AdminUserController` 用户 CRUD（末位管理员保护/禁止操作自身）+ 系统页「用户管理」tab
- [x] 细粒度按钮权限：`StpInterfaceImpl.getPermissionList` 经 `RolePermissions` 注册表返回权限码（ADMIN 通配 `*`）+ 前端 `v-perm` 指令。※ 各角色权限矩阵标 `TODO(BIZ)` 待确认
- [x] 采购收书前端页：`views/purchase/index.vue`（收书批次创建/结批 + 供应商 CRUD），路由从 Placeholder 切真实页
- [x] 工作台 dashboard 数字卡片接真实统计接口（今日入库/待上架/待发货/异常单）：`AdminDashboardController` + `DashboardService` 经 BookItem/Order Service 计数
- [x] 高价书 RARE 提醒进消息中心（PRD 3.6）：ScanService 判 RARE 时经 `MessageService.publishDeduped` 写 WARN 消息（按 ISBN+24h 去重），PDA 横幅保留
- [x] 库存聚合视图内存分组 → SQL GROUP BY：`BookItemMapper.aggregatePage/aggregateGroupCount/locationDist` 分页聚合，仅本页取库位分布
- [x] 报表销售额依赖 orders.paid_at 兜底口径：`ReportMapper.dailySales` 改 `COALESCE(paid_at, created_at)`，缺付款时间按建单日计
- [x] 前端构建 chunk >500KB 告警：report 页 echarts 改按需引入（1.13MB→555KB）+ vite manualChunks 拆 element-plus/vue/vendor。※ element-plus 全量按需化（unplugin）为更深一步优化，未做
- [ ] 03 文档第 8 节 P0 验收项逐条复核（并发 20 PDA 压测已部分覆盖：100 并发发码/双渠道并发出单）

## 运行速查

```bash
docker compose up -d mysql redis          # Redis 宿主端口 6382（6379-6381 被其他项目占用）
cd tserp && mvn spring-boot:run -pl tserp-server   # mvn 用 C:\Users\JAN\tools\apache-maven-3.9.9\bin\mvn.cmd
cd tserp-admin && pnpm dev                # http://localhost:5173
# PDA: tserp-pda gradle assembleDebug → 模拟器 AVD tserp_pda（服务器地址 http://10.0.2.2:8080）
# 登录 admin/admin123; Knife4j http://localhost:8080/doc.html
```
