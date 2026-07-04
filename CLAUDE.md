# TSERP — 二手图书行业 ERP

> 本文件是 Claude Code 的项目引导。开始任何编码前，先读 docs 中对应文档。

## 项目是什么

二手图书 ERP：PDA 扫 ISBN 分拣 → 匹配孔夫子在售价做价值评估 → 一书一码入库绑库位 → 信息补全 + AI 图片优化 → 多平台上架（孔夫子/拼多多/淘宝/抖店，自用型应用 API；多抓鱼/转转走 RPA 半自动）→ 订单归集 → 防超卖联动下架 → 波次拣货发货 → 进销存报表。

## 文档地图（必读顺序）

1. `01-PRD-二手图书ERP产品需求文档.md` — 业务需求与流程
2. `02-系统架构与数据模型设计.md` — 架构与 ER 概览
3. `03-开发文档-后端.md` — **后端实现依据**：工程结构/规范/完整DDL/API契约/核心逻辑
4. `04-开发文档-前端与PDA.md` — Web 后台与 Android PDA 实现依据
5. `05-任务拆解与实施计划.md` — 按此顺序开发，每个任务有验收标准

## 技术栈（已锁定，勿更换）

- 后端：JDK17 + Spring Boot 3.2 + MyBatis-Plus + MySQL8 + Redis7(Redisson) + Sa-Token + Knife4j + Flyway，Maven 多模块（tserp-common/api/server/pdd-proxy/spider）
- Web：Vue3 `<script setup>` + TS + Vite + Element Plus + Pinia
- PDA：Kotlin + Compose，minSdk24，Room 离线队列，Retrofit

## 硬性约束（违反即返工）

1. **一书一码**：`book_item` 是库存最小单位，任何库存变动必须写 `stock_log`。
2. **幂等**：所有 PDA 写接口带 `requestId`，服务端 Redis SETNX 去重。
3. **聚合链接为主模型**：listing 默认 AGGR（ISBN+品相一链接多库存），高价书 SINGLE；出单 FIFO 分配 book_item（Redisson 锁+条件更新），跨渠道同步可售数、售罄才下架；入库自动补货。见 03 文档 6.2/6.7。
4. **金额用 BigDecimal / DECIMAL(10,2)**；枚举 DB 存字符串码值。
5. **价格源**：孔网无对外 API。PriceSourceProvider 双通道（第三方数据服务+自建爬虫 tserp-spider，QPS≤0.5 严格限速），降级到价格快照；孔网上架/订单走批量模板+RPA（KongfzRpaAdapter）。秘钥 AES 加密入库。
6. **拼多多敏感数据**只能在 tserp-pdd-proxy（拼多多云部署）内解密，主库不落明文收件人。
7. DDL 变更只能新增 Flyway 迁移文件，禁止改已提交的迁移。
8. 跨模块只调 Service 接口，不跨模块访问 Mapper。

## 常用命令

```bash
# 后端
cd tserp && mvn clean package -DskipTests
mvn spring-boot:run -pl tserp-server
mvn test -pl tserp-server                 # 单测（定价引擎/防超卖/成本分摊必须过）
# 前端
cd tserp-admin && pnpm i && pnpm dev      # 代理 /api → :8080
# 环境
docker compose up -d mysql redis          # 本地依赖
```

## 开发流程约定

- 按 `05-任务拆解与实施计划.md` 的任务编号顺序开发，一个任务一个分支/一次提交组。
- 每个任务完成需：编译通过 + 相关单测通过 + Knife4j 可见新接口 + 更新任务清单勾选。
- Mock 优先：渠道适配器先实现 `MockChannelAdapter` 跑通全链路，再接真实平台（平台 key 由用户提供后再联调）。
- 不确定的业务规则：在代码处标 `// TODO(BIZ)` 并汇总询问，不要自行猜测定死。
