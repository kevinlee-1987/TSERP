# TSERP 前端（Web后台）与 PDA（Android）开发文档

- 版本：V1.0 | 日期：2026-07-04
- 接口契约以《03-开发文档-后端.md》第 5 节为准，字段不一致时以后端 Knife4j 文档为准。

---

# Part A. Web 管理后台（Vue3）

## A1. 技术栈（锁定）

| 组件 | 版本 |
|---|---|
| Vue | 3.4+，`<script setup>` 组合式 API |
| Vite | 5.x |
| Element Plus | 2.x |
| Pinia | 2.x（含持久化插件） |
| Vue Router | 4.x，动态路由按角色过滤 |
| Axios | 封装：自动带 token、401跳登录、Result解包、错误统一 ElMessage |
| ECharts | 5.x（报表） |
| 模板基座 | 推荐直接基于 vue-element-plus-admin 或 pure-admin 精简 |

## A2. 工程结构

```
tserp-admin/
├── src/
│   ├── api/            # 按后端模块分文件: catalog.ts pricing.ts listing.ts ...
│   ├── components/     # 通用: 条码展示、图片九宫格上传、品相标签、状态Tag
│   ├── views/
│   │   ├── dashboard/      # 工作台(今日入库/出单/待处理)
│   │   ├── catalog/        # 书目列表/待建档审核/黑名单
│   │   ├── pricing/        # 定价规则/批量重算/高价书审核
│   │   ├── product/        # 商品上架工作台/图片处理/发布记录
│   │   ├── order/          # 订单列表/波次管理/发货/售后
│   │   ├── stock/          # 库存查询/库位管理/盘点/移库/库龄
│   │   ├── purchase/       # 供应商/收书批次
│   │   ├── report/         # 进销存/利润/人效
│   │   └── system/         # 用户角色/店铺授权/参数配置/日志
│   ├── stores/  router/  utils/
└── vite.config.ts      # /api 代理到 localhost:8080
```

## A3. 页面清单与关键交互（P0 范围加 ★）

| 页面 | 要点 |
|---|---|
| ★登录/工作台 | 数字卡片：今日入库册数、待上架、待发货、异常单 |
| ★书目-待建档 | 表格+编辑抽屉；一键"AI补全简介"（调后端接口） |
| ★定价规则 | grade_factors JSON 用表单化编辑（品相→系数行编辑）；修改后提示"重算影响 N 册" |
| ★上架工作台 | 左侧"待上架队列"＝**新 ISBN+品相组合**(聚合模式，显示在库册数)与高价书(SINGLE)；右侧详情：书目字段表单+图片区(上传/AI处理/前后对比)+各渠道标题预览 → 勾选渠道发布(AGGR 自动带 qty)。已有链接的重复入库不进此队列(自动补货)，另设"补货记录"页签供查看 |
| ★订单列表 | 渠道/状态筛选；待发货批量创建波次；打印面单入口 |
| ★波次管理 | 波次进度(已拣/缺书)；缺书任务红色高亮，一键转盘点 |
| ★库存查询 | 聚合视图(ISBN+品相+数量+库位分布) 可展开单册；单册页含全部 stock_log 时间线 |
| ★店铺授权 | 各渠道卡片：授权状态/到期时间/重新授权按钮（自用型应用OAuth跳转） |
| 盘点 | 计划创建、差异报告(盘盈盘亏确认) |
| 报表 | ECharts：日入库/出库趋势、渠道销售占比、利润瀑布、库龄分布 |

## A4. 规范

1. TypeScript 严格模式；API 层类型与后端 DTO 同名。
2. 枚举/状态文案与颜色统一在 `utils/enums.ts` 维护（与后端 tserp-api 枚举码值一致）。
3. 列表页统一使用封装的 `ProTable`（分页/搜索/列配置）组件模式。
4. 权限：指令 `v-perm="'listing:publish'"` 控制按钮级权限。

---

# Part B. PDA 端（Android 原生）

## B1. 技术栈（锁定）

| 项 | 选型 |
|---|---|
| 语言 | Kotlin 1.9+ |
| minSdk | 24 (Android 7.0)，target 34 |
| UI | Jetpack Compose + 单 Activity；大字号大按钮暗色主题 |
| 网络 | Retrofit + OkHttp（拦截器：token、requestId 注入、离线队列分流） |
| 本地库 | Room（离线操作队列 + 最近扫码缓存） |
| DI | Hilt |
| 扫码 | ScannerAdapter 抽象层（见 B3） |
| 打印 | 汉印 HPRT 蓝牙便携机（A300 系列等），CPCL 指令集，官方 Android SDK；打印内容由后端 printPayload 下发 |

## B2. App 结构与页面流

```
登录(工号+密码, token持久化)
└─ 工作台(大图标菜单: 分拣入库 / 上架绑位 / 拣货 / 盘点 / 移库 / 查询)

分拣入库流(核心，全程免触屏为目标):
  待机页(扫码框常驻焦点)
  → 扫ISBN → 结果页: 封面缩略图+书名+孔网价(最低/中位/在售数)+参考价+收购价
      +建议横幅(绿=收/红=不收/金=高价书,强提醒+震动)
  → 实体键或大按钮选品相(NEW/P10/P9/P8/P7/P6，与后端枚举一致) → 可多选缺陷标签(可跳过)
  → 确认 → 蓝牙打印条码 → 自动回到待机页(整个循环目标 ≤ 8 秒)
  异常分支: 无法识别→手输ISBN/书名搜索/拍照上传建档

上架绑位: 扫图书码 → 扫库位码 → "滴"成功音 → 循环
拣货: 领波次 → 按 seq 显示"库位+书名+图书码后6位" → 到位扫图书码核对
      → 错书红屏震动 / 缺书上报 → 波次完成汇总
盘点/移库/查询: 均为 扫库位→扫书 的循环模式
```

## B3. 扫描头适配（关键）

```kotlin
interface ScannerAdapter {
  fun init(ctx: Context); fun release()
  val scanResults: Flow<String>
}
实现优先级:
1. BroadcastScannerAdapter  // 广播模式(Intent action + extra key 设置页可配置)
2. KeyboardWedgeAdapter     // 键盘模拟兜底(隐藏EditText捕获+回车分帧)

★当前设备=商米 L2s(默认预设，开箱即用):
  · 系统内置"扫码大师"App，输出模式设为"广播"
  · action = com.sunmi.scanner.ACTION_DATA_CODE_RECEIVED, extra key = "data"
  · 系统 Android 9(L2s)/12(L2s Pro)，均满足 minSdk24；蓝牙 5.0 可连汉印打印机
  · 扫码大师中开启 EAN-13/ISBN 附加码，关闭多余码制提升解码速度
  · 后续换机型走设置页预设: 优博讯(android.intent.ACTION_DECODE_DATA/barcode_string)、
    iData(android.intent.action.SCANRESULT/value)、东集、斑马DataWedge
```

## B4. 离线队列（弱网必备）

```
写操作(inbound/bind/pick/confirm/move/stocktake) 统一经 OfflineQueue:
  在线 → 直接请求, 失败(网络类异常)入 Room 队列
  队列: {uuid=requestId, api, bodyJson, createdAt, retryCount}
  前台 Service 监听网络恢复 → FIFO 重放(服务端按 requestId 幂等)
  UI 顶栏常驻"待同步 N 条"角标; 超24h未同步强提醒
注意: /pda/scan(查询)不入队; 离线时 inbound 允许"盲收"—仅记录ISBN+品相,
     条码流水号从本机预取号段(登录时向服务端申请100个号段)保证离线也能打印
```

## B5. 验收标准（PDA P0）

1. 扫码到显示参考价：缓存命中 ≤1s；单册完整入库循环 ≤8s。
2. 断网 30 分钟连续入库 50 册，恢复后数据完整同步无重复。
3. 在至少 1 款真机 PDA（广播模式）+ 1 把 USB 扫码枪（键盘模式）验证通过。
4. 高价书提醒：命中 RARE 时强制弹窗+震动，需人工确认才能继续。
