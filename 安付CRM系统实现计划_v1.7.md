# 安付 CRM 系统实现计划

| 项目 | 内容 |
|---|---|
| 文档版本 | V1.0 |
| 依据文档 | 安付CRM系统需求文档_v1.7.md |
| 建设目标 | 正式可上线系统 |
| 技术栈 | Vue3 + TypeScript + Spring Boot + MySQL |
| 移动端形态 | H5（浏览器 / 微信内打开） |
| 文档状态 | 待评审 |

> 本计划以需求文档的已确认决策 D-01 至 D-10、业务规则 BR-01 至 BR-30、页面跳转表和验收清单为依据。现有两份 HTML 原型作为交互与字段参考，不作为生产代码直接使用。

---

## 1. 计划概述

### 1.1 建设目标

建设一套可上线运行的安付 CRM，包含：

1. 业务员移动端 H5：登录注册、实名、客户、商品、报价、合同、签署、待办、公海线索、地图、个人中心。
2. Web 管理后台：数据看板、公海线索导入与分配、全局客户、商品管理、账号资料、操作日志、系统设置。
3. 客户合同签署页：通过签署链接免登录访问，完成手写签名。
4. 后端服务：认证鉴权、数据权限、业务规则、金额计算、文件存储、定时任务、操作日志。
5. 数据库与部署体系：MySQL、Redis、对象存储、Nginx、Docker、备份与监控。

### 1.2 范围边界

**本期实现**

- 需求文档第 3、4 章全部功能。
- 已确认决策 D-01 至 D-10。
- 后台系统设置四项配置。
- 真实可用的客户签署链接。
- 前后端分离、数据库存储、服务端鉴权。

**本期不做**

- 收款、安装、交付、售后模块（D-01）。
- 原生 App、微信小程序（本期只做 H5）。
- 多租户、多公司隔离。
- 移动端快捷入口自定义（D-08）。
- 报价“接受/拒绝”状态（D-10）。
- 线索导入自定义字段映射。
- 独立网址导航应用的前端页面（本期只维护配置数据）。

### 1.3 实施原则

| 原则 | 说明 |
|---|---|
| 需求先行 | 以需求文档和本计划为基线，变更走评审并更新文档。 |
| 金额服务端计算 | 报价、合同金额全部由后端计算，前端只展示，禁止信任前端传值。 |
| 数据权限内建 | 业务员数据范围在服务端统一拦截，不依赖前端隐藏。 |
| 快照留痕 | 报价、合同保存商品与价格快照，商品改价不影响历史单据。 |
| 隐私最小化 | 客户签署页不返回成本、利润、完整身份证等内部信息。 |
| 可迁移 | 数据库结构用 Flyway 管理，环境配置外置，支持从原型数据迁移。 |

---

## 2. 技术架构

### 2.1 技术选型

| 层次 | 选型 | 说明 |
|---|---|---|
| 移动端 | Vue 3 + TypeScript + Vite + Vant 4 + Pinia + Vue Router + Axios | 430px 手机端 H5，适配微信内置浏览器 |
| 管理后台 | Vue 3 + TypeScript + Vite + Element Plus + ECharts | 桌面端后台，表格、弹窗、图表 |
| 签署页 | Vue 3 + Vant + Canvas | 独立公开路由，免登录，移动端优先 |
| 后端 | Java 17（兼容 21）+ Spring Boot 3.x + Spring Security 6 | REST API，JWT 鉴权，RBAC 与数据范围 |
| 持久层 | MyBatis-Plus + MySQL 8.0 | 事务、乐观锁、分页 |
| 缓存 | Redis 7 | 登录态、刷新令牌、验证码、限流、序列号 |
| 数据库迁移 | Flyway | 版本化建表与数据迁移 |
| 文件存储 | MinIO（或阿里云 OSS） | 商品图片、签名图片 |
| Excel | EasyExcel | 线索导入、模板下载 |
| 地图 | 腾讯地图 GL JS + WebService API | 地图展示、选点、逆地理编码、路线规划 |
| 定时任务 | Spring Scheduling + 数据库配置 | 待办推送、跨天清理、序列号兜底 |
| 接口文档 | springdoc-openapi | 自动生成 OpenAPI 3 |
| 部署 | Docker Compose + Nginx + HTTPS | 单域名多路径部署 |
| 测试 | JUnit 5 + Testcontainers + Playwright | 单测、集成、端到端 |

### 2.2 系统架构

```
┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐
│  移动端 H5        │  │  管理后台 Web     │  │  客户签署页       │
│  /                │  │  /admin          │  │  /sign/:no       │
└────────┬─────────┘  └────────┬─────────┘  └────────┬─────────┘
         │                     │                     │
         └─────────────────────┼─────────────────────┘
                               │ HTTPS
                        ┌──────▼──────┐
                        │    Nginx    │
                        │ 静态资源/反向代理 │
                        └──────┬──────┘
                               │ /api
                     ┌─────────▼─────────┐
                     │   Spring Boot     │
                     │ 认证 / 权限 / 业务  │
                     │ 金额 / 状态机 / 日志 │
                     └───┬────┬────┬─────┘
                         │    │    │
              ┌──────────▼┐ ┌─▼───┐ ┌▼──────────┐
              │ MySQL 8   │ │Redis│ │ MinIO/OSS │
              └───────────┘ └─────┘ └───────────┘
                         │
          ┌──────────────┼──────────────┐
          │              │              │
   ┌──────▼─────┐ ┌──────▼─────┐ ┌──────▼─────┐
   │ 腾讯地图 API │ │ 短信/实名   │ │ 企微机器人  │
   └────────────┘ └────────────┘ └────────────┘
```

### 2.3 代码仓库结构

```
crm/
├─ backend/                  Spring Boot 服务
│  ├─ src/main/java/...      controller/service/mapper/domain
│  ├─ src/main/resources/    application.yml、Flyway SQL
│  └─ src/test/              单测与集成测试
├─ web-mobile/               业务员 H5
│  ├─ src/pages/             页面
│  ├─ src/components/        公共组件
│  ├─ src/stores/            Pinia
│  └─ src/api/               接口封装
├─ web-admin/                管理后台
│  ├─ src/views/             视图
│  ├─ src/components/        表格、弹窗、导入向导
│  └─ src/api/
├─ web-sign/                 客户签署页（也可并入 web-mobile 的公开路由）
├─ deploy/
│  ├─ docker-compose.yml
│  ├─ nginx.conf
│  └─ .env.example
└─ docs/
   ├─ 需求文档.md
   ├─ 实现计划.md
   └─ openapi.json
```

### 2.4 环境划分

| 环境 | 用途 | 数据 |
|---|---|---|
| dev | 本地开发 | 开发种子数据 |
| staging | 联调、UAT、演示 | 脱敏测试数据 |
| prod | 正式生产 | 真实业务数据 |

三套环境使用独立的数据库、Redis、MinIO Bucket 与第三方 Key；生产密钥只放在部署环境变量或密钥管理中。

---

## 3. 数据模型设计

### 3.1 设计约定

- 所有业务表使用 BIGINT 主键，统一审计字段 `created_at`、`updated_at`、`created_by`、`updated_by`。
- 金额统一 `DECIMAL(12,2)`，数量 `INT`，禁止浮点。
- 关键业务单据使用业务单号唯一索引。
- 需要并发控制的表增加 `version` 字段，使用乐观锁。
- 业务员数据范围统一通过 `owner_id` 过滤。
- 身份证等敏感字段加密存储，展示时脱敏。
- 删除策略：
  - 商品、商品分组使用逻辑删除或停用，不物理删除已被报价引用的商品。
  - 账号删除前需校验名下业务数据，详见 4.7。
- 日志表只增不改，后台“清空”实现为归档隐藏，不物理删除。

### 3.2 数据表清单

| 表名 | 用途 | 关键字段 | 关键索引 |
|---|---|---|---|
| `sys_user` | 业务员与管理员 | phone、password_hash、name、role、status、real_name、id_card_cipher、id_verified | uk_phone、idx_role_status |
| `customer` | 客户 | owner_id、name、contact、phone、province/city/district/address、lat/lng、source、status、summary、next_follow_at | idx_owner_status、idx_name、idx_phone、idx_district |
| `customer_follow` | 客户跟进记录 | customer_id、content、operator_id、created_at | idx_customer_time |
| `lead` | 公海线索 | name、credit_code、contact、phone、province/city/district/address、raw_address、source、status、import_batch_id | idx_credit_code、idx_status、idx_district |
| `import_batch` | 线索导入批次 | file_name、total/success/duplicate/invalid、status、preview_json、created_by | idx_created_at |
| `product_group` | 商品分组 | name、sort、deleted | uk_name |
| `product` | 商品 | group_id、name、brand_cn、brand_en、model、tag、mode、unit、cost、price、channel_price、status、image_url、remark、sort、version | idx_group_status、idx_name |
| `product_vas` | 商品增值服务 | product_id、name、payer、billing、price、sort | idx_product |
| `product_spec` | 商品参数 | product_id、name、value、sort | idx_product |
| `quote` | 报价单 | quote_no、owner_id、customer_id、customer_name、status、goods_amount、vas_me_amount、vas_self_amount、discount_amount、total_amount、cost_amount、profit_amount、version | uk_quote_no、idx_owner_status、idx_customer |
| `quote_item` | 报价商品明细 | quote_id、product_id、product_name、brand、model、mode、unit、qty、sale_price、cost_price、line_amount | idx_quote |
| `quote_item_vas` | 报价增值服务快照 | quote_item_id、name、payer、billing、price、qty | idx_item |
| `quote_change_log` | 报价修改历史 | quote_id、old_total、new_total、operator_id、created_at | idx_quote_time |
| `contract` | 合同 | contract_no、owner_id、customer_id、quote_id、customer_name、total_amount、status、signer_name、signer_id_card_cipher、signer_phone、signer_address、pay_type、pay_amount、sign_code_hash、client_signed_at、sales_signed_at、voided_at、voided_by、void_reason、version | uk_contract_no、idx_owner_status、idx_customer、idx_sign_code |
| `contract_item` | 合同商品快照 | contract_id、product_name、brand、model、mode、unit、qty、sale_price、cost_price、line_amount | idx_contract |
| `todo` | 待办 | owner_id、title、source、due_at、done、completed_at、memo | idx_owner_due、idx_owner_done |
| `operation_log` | 操作日志 | actor_id、actor_name、actor_type、type、target、detail、ip、created_at、archived | idx_time、idx_type、idx_actor |
| `sys_setting` | 系统设置 | setting_key、value_json、updated_by、updated_at | uk_key |
| `nav_group` | 网址导航分组 | name、sort、deleted | uk_name |
| `nav_link` | 网址导航链接 | group_id、name、url、sort、enabled | idx_group_sort |
| `biz_sequence` | 单号序列 | prefix、seq_date、current_value | uk_prefix_date |
| `contract_sign_record` | 签署记录 | contract_id、role、signature_url、ip、user_agent、signed_at | idx_contract |

### 3.3 状态字典

| 枚举 | 值 | 对应中文 |
|---|---|---|
| 用户角色 `role` | `SALES` / `ADMIN` | 业务员 / 管理员 |
| 用户状态 `status` | `PENDING` / `ACTIVE` / `FROZEN` | 待审核 / 正常 / 冻结 |
| 客户状态 `status` | `FOLLOWING` / `PENDING_SIGN` / `SIGNED` / `ABANDONED` | 跟进中 / 待签约 / 已签约 / 已放弃 |
| 报价状态 `status` | `DRAFT` / `SENT` | 草稿 / 已发送 |
| 合同状态 `status` | `PENDING_CUSTOMER` / `PENDING_SALES` / `ACTIVE` / `VOIDED` | 待客户签署 / 待业务员签署 / 正式成立 / 已作废 |
| 商品状态 `status` | `ENABLED` / `DISABLED` | 启用 / 停用 |
| 线索状态 `status` | `PENDING` / `CLAIMED` / `ASSIGNED` | 待认领 / 已认领 / 已分配 |
| 计费模式 `mode` | `ONE_TIME` / `YEARLY` / `BUYOUT` | 一次性 / 年费制 / 买断制 |
| 增值服务收费方 `payer` | `ME` / `CUSTOMER` | 付费给我 / 自行购买 |

### 3.4 核心约束

1. 报价总额、合同金额、利润全部由后端计算并落库快照。
2. 报价单号唯一，格式 `Q + yyyyMMdd + 3 位流水`；合同号唯一，格式 `HT + yyyyMMdd + 2 位流水`。
3. 同一客户可有多份报价，合同取该客户最新一份报价生成。
4. 合同商品与价格使用生成时快照，后续商品改价不影响合同。
5. 客户状态只能按需求文档 6.1 流转，状态变更统一走领域服务。
6. 合同状态只能按需求文档 6.2 流转，签署与作废使用乐观锁防止并发重复处理。
7. 账号手机号全局唯一；身份证号加密存储，仅返回脱敏值。
8. 线索按统一社会信用代码去重，空信用代码不参与去重。
9. 停用商品不能被加入新报价。
10. 成本价只出现在内部接口，公开签署接口与客户长图不返回。

### 3.5 原型数据迁移

| 场景 | 处理 |
|---|---|
| 无历史数据 | 仅初始化管理员账号、默认商品分组、预置业务员（可选） |
| 有原型 localStorage 数据 | 导出 JSON，编写一次性迁移脚本，按字段映射导入，保留原单号 |
| 历史客户状态“待安装/已交付” | 有正式成立合同转“已签约”，其余转“跟进中”，原状态写入摘要或备注 |
| 历史报价状态“已接受/已拒绝” | 统一迁移为“已发送” |
| 历史收款字段 | 不迁移，不展示 |

迁移必须在 staging 演练两次，核对客户数、报价数、合同数、金额合计后再上生产。

---

## 4. 后端实现设计

### 4.1 认证与登录态

| 能力 | 设计 |
|---|---|
| 移动端登录 | `POST /api/mobile/auth/login`，手机号 + 密码；SALES/ADMIN 均可登录 |
| 后台登录 | `POST /api/admin/auth/login`，仅 ADMIN 可登录 |
| 密码存储 | BCrypt，强度 10 以上 |
| 访问令牌 | JWT，短期有效，包含 userId、role、tokenVersion |
| 刷新令牌 | HttpOnly + Secure + SameSite Cookie，Redis 存储，支持自动续期 |
| 登录态保持 | H5 启动时用刷新令牌换取访问令牌，实现 D-07 自动恢复 |
| 退出登录 | 删除 Redis 刷新令牌，清除 Cookie，tokenVersion +1 |
| 账号冻结 | 冻结时 tokenVersion +1，旧令牌立即失效 |
| 短信验证码 | Redis 存储，5 分钟有效，发送间隔 60 秒，演示环境可配置固定码 |
| 实名认证 | 姓名 + 18 位身份证校验；正式环境接第三方实名服务；身份证加密存储 |
| 登录限流 | 同一手机号与 IP 失败次数限制，防暴力破解 |

### 4.2 权限与数据范围

| 角色 | 后端规则 |
|---|---|
| SALES | 客户、报价、合同、待办仅 `owner_id = 当前用户`；商品仅启用；线索全部可见 |
| ADMIN | 全部业务数据；后台管理接口仅 ADMIN 可访问 |
| 客户签署 | 公开接口，不登录；凭合同号 + 签署码访问 |

实现方式：

- Spring Security 过滤器解析 JWT，写入当前用户上下文。
- 自定义 `@DataScope` 或 Service 层统一拼装 `owner_id` 条件。
- 所有按 ID 查询的接口必须同时校验归属，禁止只按主键查询。
- 后台接口统一 `/api/admin/**` 前缀，移动端 `/api/mobile/**`，公开接口 `/api/public/**`。

### 4.3 核心业务服务

| 服务 | 职责 |
|---|---|
| `QuoteCalculator` | 商品合计、增值服务、优惠上限、总额、成本、利润计算 |
| `QuoteService` | 创建、编辑、单号生成、修改历史、状态变更 |
| `ContractService` | 基于最新报价生成合同、快照、作废、状态流转 |
| `SignService` | 签署链接生成与校验、客户签名、业务员签名、签署记录 |
| `CustomerService` | 新建、同名校验、跟进、放弃、状态流转、重分配 |
| `LeadService` | 线索查询、认领、分配、导入预览与确认 |
| `ProductService` | 商品、分组、排序、改价、上下架、启用校验 |
| `TodoService` | 增删改查、完成、计数、跨天清理 |
| `DashboardService` | 指标卡与业务员业绩统计 |
| `OperationLogService` | 统一日志写入、查询、归档 |
| `SettingService` | 推送、公司信息、模板、导航配置 |
| `SequenceService` | 报价号、合同号生成，数据库原子更新 |

金额计算在后端执行，请求只传商品 ID、数量、成交价、优惠与勾选的服务 ID；后端重新读取商品成本、状态与增值服务配置，拒绝停用商品与非法价格。

### 4.4 接口清单

#### 4.4.1 认证与个人

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/mobile/auth/login` | 移动端登录 |
| POST | `/api/mobile/auth/register` | 业务员注册 |
| POST | `/api/mobile/auth/sms-code` | 发送验证码 |
| POST | `/api/mobile/auth/real-name` | 实名认证 |
| POST | `/api/mobile/auth/refresh` | 刷新访问令牌 |
| POST | `/api/mobile/auth/logout` | 退出登录 |
| GET | `/api/mobile/me` | 当前用户信息 |
| PUT | `/api/mobile/me/password` | 修改密码 |
| PUT | `/api/mobile/me/phone` | 修改手机号 |
| POST | `/api/admin/auth/login` | 后台登录 |
| POST | `/api/admin/auth/logout` | 后台退出 |
| GET | `/api/admin/me` | 当前管理员 |

#### 4.4.2 工作台与客户

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/mobile/home/summary` | 今日/明日待办数、已签约客户数 |
| GET | `/api/mobile/customers` | 客户列表，支持 status、keyword、分页 |
| POST | `/api/mobile/customers` | 新建客户，支持同名二次确认 |
| GET | `/api/mobile/customers/check-name` | 同名校验 |
| GET | `/api/mobile/customers/{id}` | 客户详情 |
| POST | `/api/mobile/customers/{id}/follows` | 新增跟进 |
| POST | `/api/mobile/customers/{id}/abandon` | 放弃客户 |
| POST | `/api/mobile/geo/reverse` | 逆地理编码 |
| GET | `/api/admin/customers` | 后台客户列表与查询 |
| GET | `/api/admin/customers/{id}` | 后台客户详情 |
| POST | `/api/admin/customers/{id}/reassign` | 重新分配归属 |

#### 4.4.3 线索、商品

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/mobile/leads` | 公海线索列表，支持 keyword |
| POST | `/api/mobile/leads/{id}/claim` | 认领线索 |
| GET | `/api/mobile/products` | 启用商品列表，支持 keyword、groupId |
| GET | `/api/mobile/product-groups` | 商品分组 |
| GET | `/api/admin/leads` | 后台线索列表与筛选 |
| POST | `/api/admin/leads/{id}/assign` | 单条分配 |
| POST | `/api/admin/leads/batch-assign` | 批量分配 |
| POST | `/api/admin/leads/import/preview` | 上传文件并预览 |
| POST | `/api/admin/leads/import/confirm` | 确认导入 |
| GET | `/api/admin/leads/import/template` | 下载模板 |
| GET | `/api/admin/product-groups` | 分组列表 |
| POST | `/api/admin/product-groups` | 新增分组 |
| PUT | `/api/admin/product-groups/{id}` | 重命名分组 |
| DELETE | `/api/admin/product-groups/{id}` | 删除空分组 |
| PUT | `/api/admin/product-groups/sort` | 分组排序 |
| GET | `/api/admin/products` | 商品列表 |
| POST | `/api/admin/products` | 新增商品 |
| PUT | `/api/admin/products/{id}` | 编辑商品 |
| PATCH | `/api/admin/products/{id}/price` | 快速改价 |
| PATCH | `/api/admin/products/{id}/status` | 上下架 |
| PUT | `/api/admin/products/sort` | 商品排序 |
| POST | `/api/admin/products/ai-fill` | AI 填写（可先接大模型，失败时降级为空） |

#### 4.4.4 报价与合同

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/mobile/quotes` | 报价列表，支持 keyword、分页 |
| POST | `/api/mobile/quotes/calc` | 金额试算，不落库 |
| POST | `/api/mobile/quotes` | 新建报价 |
| GET | `/api/mobile/quotes/{no}` | 报价详情 |
| PUT | `/api/mobile/quotes/{no}` | 修改报价并记录历史 |
| GET | `/api/mobile/quotes/{no}/export` | 导出所需数据（长图由前端渲染） |
| GET | `/api/mobile/contracts` | 合同列表 |
| POST | `/api/mobile/contracts` | 基于报价生成合同 |
| GET | `/api/mobile/contracts/{no}` | 合同详情 |
| POST | `/api/mobile/contracts/{no}/void` | 作废合同 |
| POST | `/api/mobile/contracts/{no}/sign-link` | 生成/复制签署链接 |
| POST | `/api/mobile/contracts/{no}/sales-sign` | 业务员签署 |
| GET | `/api/public/contracts/{no}/sign` | 公开签署页数据 |
| POST | `/api/public/contracts/{no}/sign` | 客户提交签名 |

#### 4.4.5 待办、看板、账号、日志、设置

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/mobile/todos` | 待办列表，支持日期/状态 |
| POST | `/api/mobile/todos` | 新增待办 |
| PUT | `/api/mobile/todos/{id}` | 编辑待办 |
| DELETE | `/api/mobile/todos/{id}` | 删除待办 |
| PATCH | `/api/mobile/todos/{id}/done` | 完成/取消完成 |
| GET | `/api/mobile/todos/counts` | 全部/今日/明日计数 |
| GET | `/api/mobile/map/customers` | 当前用户可见的已定位客户 |
| GET | `/api/mobile/map/route` | 今日线路规划 |
| GET | `/api/admin/dashboard` | 指标卡与业绩 |
| GET | `/api/admin/accounts` | 账号列表 |
| POST | `/api/admin/accounts/{id}/approve` | 审核通过 |
| POST | `/api/admin/accounts/{id}/reject` | 审核拒绝 |
| PUT | `/api/admin/accounts/{id}` | 编辑密码/手机号 |
| POST | `/api/admin/accounts/{id}/freeze` | 冻结 |
| POST | `/api/admin/accounts/{id}/unfreeze` | 解冻 |
| DELETE | `/api/admin/accounts/{id}` | 删除业务员 |
| GET | `/api/admin/admins` | 管理员列表 |
| POST | `/api/admin/admins` | 新增管理员 |
| PUT | `/api/admin/admins/{id}` | 编辑管理员 |
| DELETE | `/api/admin/admins/{id}` | 删除管理员 |
| GET | `/api/admin/logs` | 日志查询 |
| POST | `/api/admin/logs/archive` | 归档隐藏（替代物理清空） |
| GET | `/api/admin/settings` | 读取系统设置 |
| PUT | `/api/admin/settings/push` | 保存推送配置 |
| POST | `/api/admin/settings/push/test` | 测试发送 |
| PUT | `/api/admin/settings/company` | 保存公司信息 |
| GET | `/api/admin/settings/import-template` | 下载导入模板 |
| GET | `/api/admin/nav/groups` | 导航分组 |
| POST | `/api/admin/nav/groups` | 新增分组 |
| PUT | `/api/admin/nav/groups/{id}` | 编辑分组 |
| DELETE | `/api/admin/nav/groups/{id}` | 删除空分组 |
| GET | `/api/admin/nav/links` | 链接列表 |
| POST | `/api/admin/nav/links` | 新增链接 |
| PUT | `/api/admin/nav/links/{id}` | 编辑链接 |
| DELETE | `/api/admin/nav/links/{id}` | 删除链接 |

### 4.5 关键实现细则

#### 4.5.1 报价

1. 新建报价状态 `DRAFT`；编辑保存后状态改为 `SENT`。
2. 单号通过 `biz_sequence` 原子自增；并发失败重试。
3. 优惠超过上限直接拒绝，返回明确错误码。
4. 停用商品、非本人客户（业务员）一律拒绝。
5. 编辑时写入 `quote_change_log` 与操作日志。
6. 报价长图由前端根据详情数据渲染；后端保证返回快照与成本字段仅内部可见。

#### 4.5.2 合同与签署

1. 生成合同必须传报价单号；后端校验报价归属与状态。
2. 合同保存商品、价格、客户、签约人、约定收款快照。
3. 签署码使用 `SecureRandom` 生成 32 位 URL-safe 字符串，数据库只存哈希。
4. 公开签署接口校验：
   - 合同号存在；
   - 签署码哈希匹配；
   - 状态为 `PENDING_CUSTOMER`；
   - 未过期（可配置有效期，默认长期直至作废）；
   - IP + 合同号限流。
5. 客户签署：保存签名图片到 MinIO，写 `contract_sign_record`，状态改 `PENDING_SALES`，客户状态不变。
6. 业务员签署：状态改 `ACTIVE`，客户状态改 `SIGNED`，写跟进记录与日志。
7. 作废：仅非作废合同可操作；状态 `VOIDED`，客户回 `FOLLOWING`，删除该客户“安装”类待办，写日志。
8. 所有状态变更使用 `version` 乐观锁，重复提交返回“状态已变化”。

#### 4.5.3 线索导入

1. 上传文件先落临时批次，解析结果存 `import_batch.preview_json`。
2. 预览返回总数、可导入、重复、异常、区县统计与前 8 条。
3. 确认导入按批次 ID 执行，使用事务批量写入，防止重复提交。
4. 去重范围：已有线索、已有客户、本次文件内部。
5. 地址解析：
   - 省市区字典 + 正则；
   - 默认山东省、淄博市；
   - 无法识别区县记为“其他”；
   - 兼容“博山城西街道”等省略写法。
6. 门店名清洗：去除“（个体工商户）”与末尾短括注。
7. 导入完成后记录日志并返回统计。

#### 4.5.4 账号管理

1. 注册账号状态 `PENDING`，后台通过后 `ACTIVE`。
2. 拒绝：删除申请记录并写日志，手机号可重新注册。
3. 冻结：状态 `FROZEN`，tokenVersion +1，登录被拒。
4. 删除业务员：
   - 若名下存在客户、报价、合同、待办，禁止直接删除，提示先重分配；
   - 无业务数据时允许删除并写日志；
   - 该规则需产品确认，属于数据完整性保护。
5. 管理员至少保留一个；删除自己时清除当前登录态。

#### 4.5.5 日志

- 通过 AOP 或显式调用写入，字段包含操作人、角色、类型、对象、详情、IP、时间。
- 关键操作必须记录：报价新建/修改、合同生成/签署/作废、客户放弃/重分配、认领、商品改价/上下架、线索导入/分配、账号审核/冻结/删除、系统设置修改。
- 后台“清空”改为归档：设置 `archived=1`，默认列表不展示，数据库不物理删除。

#### 4.5.6 定时任务

| 任务 | 频率 | 说明 |
|---|---|---|
| 待办推送 | 每分钟检查配置时间 | 到点且当日未推送则按业务员汇总今日未完成待办，发企微机器人 |
| 待办跨天清理 | 每日 00:05 | 删除或归档完成日期早于今天的已完成待办 |
| 登录态清理 | 每小时 | 清理过期刷新令牌与验证码 |
| 导入批次清理 | 每日 | 清理超过保留期的临时预览数据 |

### 4.6 统一接口规范

响应结构：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

分页结构：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [],
    "total": 0,
    "page": 1,
    "pageSize": 20
  }
}
```

| 错误码 | 含义 |
|---|---|
| 0 | 成功 |
| 40001 | 参数校验失败 |
| 40101 | 未登录或令牌失效 |
| 40301 | 无权限或数据范围不允许 |
| 40401 | 资源不存在 |
| 40901 | 状态冲突或重复提交 |
| 40902 | 单号生成冲突 |
| 42201 | 业务规则不满足（如优惠超限、停用商品） |
| 42901 | 请求过于频繁 |
| 50000 | 服务器内部错误 |

---

## 5. 前端实现设计

### 5.1 移动端 H5

#### 5.1.1 路由

| 路由 | 页面 | 对应原型 |
|---|---|---|
| `/login` | 登录/注册 | `p-login` |
| `/home` | 工作台 | `p-home` |
| `/customers` | 客户列表 | `p-customers` |
| `/customers/:id` | 客户详情 | `p-customer-detail` |
| `/products` | 商品查看 | `p-products` |
| `/quotes` | 报价列表 | `p-quotes` |
| `/quotes/new` | 新建报价 | `p-quote-new` |
| `/quotes/:no/edit` | 编辑报价 | `p-quote-new` 编辑态 |
| `/quotes/history` | 历史报价 | `p-quote-history` |
| `/quotes/pick` | 选品 | `p-quote-pick` |
| `/contracts` | 合同列表 | `p-contracts` |
| `/contracts/:no` | 合同详情 | `p-contract-detail` |
| `/todos` | 待办 | `p-todos` |
| `/leads` | 公海线索 | `p-leads` |
| `/map` | 地图线路 | `p-map` |
| `/mine` | 我的 | `p-mine` |
| `/sign/:no` | 客户签署页 | `p-csign`，公开路由 |

#### 5.1.2 关键实现

1. **登录守卫**：启动先尝试刷新令牌；有登录态直接进工作台，无则进登录页；`/sign/:no` 不经过登录守卫。
2. **底部 Tab**：工作台、客户、待办、我的；切换清空页面栈。
3. **搜索**：客户、商品、报价、线索四个列表统一使用 300ms 防抖搜索，筛选条件写入 URL query，返回页面时保留。
4. **报价草稿**：新建报价的客户、商品、优惠暂存 Pinia；进入选品页再返回不丢失。
5. **金额展示**：全部使用后端试算结果；本地只做输入即时反馈，提交前必须调用试算。
6. **报价长图**：使用 html2canvas 对隐藏的 A4 模板截图，模板中不渲染成本与利润。
7. **签名画布**：处理高清屏缩放、触摸事件、清空重签、空签名校验。
8. **待办时间**：日期时间选择器 + 自然语言解析（如“明天下午 3 点”），最终传 ISO 时间。
9. **地图**：腾讯地图 GL JS；选点支持浏览器定位与逆地理编码；地图 Key 按域名白名单限制。
10. **兼容性**：适配 iOS Safari、Android Chrome、微信内置浏览器；剪贴板操作在非安全上下文时提供手动复制弹窗。

### 5.2 管理后台

#### 5.2.1 路由与页面

| 路由 | 页面 |
|---|---|
| `/admin/login` | 登录 |
| `/admin/dashboard` | 数据看板 |
| `/admin/leads` | 公海线索 |
| `/admin/customers` | 全局客户 |
| `/admin/products` | 商品管理 |
| `/admin/accounts` | 账号资料 |
| `/admin/logs` | 操作日志 |
| `/admin/settings` | 系统设置 |

#### 5.2.2 关键组件

| 组件 | 说明 |
|---|---|
| `StatusTag` | 客户、报价、合同、账号、商品状态统一颜色与文案 |
| `MoneyText` | 金额格式化，右对齐，保留两位 |
| `CustomerDetailDialog` | 基本信息、跟进、待办、报价、合同，支持二级详情返回 |
| `LeadImportWizard` | 上传、预览、统计、确认导入三步 |
| `ProductEditor` | 基础信息、计费模式联动、增值服务、参数、图片上传、AI 填写 |
| `GroupManager` | 分组改名、删除空分组、保存/取消 |
| `SortableTable` | 分组与商品拖拽排序 |
| `AccountEditor` | 改密码、换手机号、验证码 |
| `NavManager` | 导航分组与链接维护 |
| `DashboardChart` | ECharts 业绩柱状图 |

#### 5.2.3 交互约定

- 所有保存操作显示 loading 并防重复提交。
- 删除、冻结、作废、清空日志等高风险操作二次确认。
- 表格分页、筛选条件与 URL 同步。
- 表单校验前端即时提示，后端错误统一 Toast。
- 导入失败展示具体行号与原因，允许下载异常明细。

### 5.3 客户签署页

- 公开路由，无登录态。
- 加载时校验合同号与签署码，失败展示统一错误页。
- 展示合同正文、签约人脱敏信息、签名区、确认按钮。
- 提交前校验手写签名，提交时防重复点击。
- 签署成功后展示成功页，不允许再次签署。
- 页面资源独立打包，避免引入后台或业务员端依赖。

---

## 6. 分阶段实施计划

> 以下阶段按依赖顺序推进，不设时间估算；每个阶段结束需通过阶段验收门禁后进入下一阶段。

### 阶段 0：项目准备与方案冻结

| 任务 | 内容 | 交付物 | 前置 |
|---|---|---|---|
| P0-01 | 冻结需求基线，确认 D-01 至 D-10 与第 11 章问题处理 | 需求基线确认记录 | 无 |
| P0-02 | 评审技术架构、接口规范与数据库设计 | 架构评审记录、OpenAPI 初稿、ER 图 | P0-01 |
| P0-03 | 输出 UI 规范与页面清单 | 移动端/后台/签署页页面清单 | P0-01 |
| P0-04 | 初始化代码仓库、分支规范、CI 流水线 | 仓库、CI 配置、代码规范 | P0-02 |
| P0-05 | 准备 dev/staging/prod 环境与域名 | 环境清单、账号清单 | P0-02 |
| P0-06 | 申请第三方服务：腾讯地图、短信、实名、企微机器人、对象存储 | Key 与配置清单 | P0-02 |

**阶段门禁**：需求、架构、数据库、接口、页面、环境六项评审通过。

### 阶段 1：基础平台与账号体系

| 任务 | 内容 | 依赖 |
|---|---|---|
| P1-01 | 后端基础框架：统一响应、异常、分页、Flyway、MyBatis-Plus、Redis | P0-02 |
| P1-02 | 移动端/后台登录、刷新令牌、退出、登录态保持 | P1-01 |
| P1-03 | JWT 鉴权、角色权限、数据范围拦截 | P1-02 |
| P1-04 | 注册、短信验证码、实名认证、待审核/冻结拦截 | P1-02 |
| P1-05 | 账号审核、业务员编辑、冻结/解冻、删除、管理员管理 | P1-03 |
| P1-06 | 文件上传与对象存储 | P1-01 |
| P1-07 | 操作日志框架与日志查询/归档 | P1-01 |
| P1-08 | 移动端框架：路由、Pinia、请求封装、登录页、Tab 布局 | P1-02 |
| P1-09 | 后台框架：登录页、主布局、导航、路由守卫 | P1-02 |

**阶段门禁**：业务员注册→后台审核→登录→实名→进入工作台闭环可用；数据范围与日志可用。

### 阶段 2：商品、线索与客户

| 任务 | 内容 | 依赖 |
|---|---|---|
| P2-01 | 商品分组、排序、商品 CRUD、增值服务、参数、图片、改价、上下架 | P1-06 |
| P2-02 | 移动端商品列表、分组筛选、关键字搜索、停用过滤 | P2-01 |
| P2-03 | 线索 Excel 模板、上传解析、预览、确认导入、去重、地址拆分 | P1-01 |
| P2-04 | 后台线索列表、搜索、区县筛选、单条分配、批量分配 | P2-03 |
| P2-05 | 移动端公海线索列表、搜索、认领转客户 | P2-04 |
| P2-06 | 客户新建（同名校验）、地图选点、列表、搜索、状态筛选 | P2-05 |
| P2-07 | 客户详情、跟进记录、放弃客户、状态流转 | P2-06 |
| P2-08 | 后台全局客户列表、详情、重新分配 | P2-07 |

**阶段门禁**：线索导入→分配/认领→客户→跟进→放弃全链路可用；搜索与数据权限正确。

### 阶段 3：报价与合同签署

| 任务 | 内容 | 依赖 |
|---|---|---|
| P3-01 | 报价金额计算服务、单号生成、报价 CRUD 与修改历史 | P2-02、P2-07 |
| P3-02 | 移动端报价列表、新建、选品、客户选择、编辑、历史、搜索 | P3-01 |
| P3-03 | 报价长图模板、成本隐藏、PNG 导出 | P3-02 |
| P3-04 | 合同生成、快照、合同详情、作废、客户状态联动 | P3-02 |
| P3-05 | 签署链接生成、公开签署页、签署码校验、客户签名 | P3-04 |
| P3-06 | 业务员签名、合同生效、客户转已签约、业绩入账 | P3-05 |
| P3-07 | 合同列表、搜索、后台合同详情 | P3-04 |

**阶段门禁**：报价→合同→客户签署→业务员签署→正式成立全链路可用；作废回退正确；客户签署页无成本信息。

### 阶段 4：待办、工作台与地图

| 任务 | 内容 | 依赖 |
|---|---|---|
| P4-01 | 待办 CRUD、筛选、完成、计数、跨天清理 | P1-08 |
| P4-02 | 工作台统计卡与快捷入口 | P2、P3、P4-01 |
| P4-03 | 地图展示、客户标记、选点、逆地理编码、线路规划 | P1-06、P2-06 |
| P4-04 | 移动端“我的”、改密码、换手机号 | P1-04 |
| P4-05 | 移动端全页面联调与空态/错误态处理 | P4-01 至 P4-04 |

**阶段门禁**：移动端全部页面与需求文档 3.1 至 3.10 对齐。

### 阶段 5：后台看板、日志与系统设置

| 任务 | 内容 | 依赖 |
|---|---|---|
| P5-01 | 数据看板指标与业务员业绩统计 | P3-06 |
| P5-02 | 后台日志筛选、刷新、归档 | P1-07 |
| P5-03 | 待办推送配置、测试发送、定时推送任务 | P4-01 |
| P5-04 | 公司信息配置与报价/合同模板接入 | P1-06 |
| P5-05 | 线索导入模板下载与导入解析统一 | P2-03 |
| P5-06 | 网址导航分组与链接维护、读取接口 | P1-01 |
| P5-07 | 后台全页面联调与权限复核 | P5-01 至 P5-06 |

**阶段门禁**：后台需求文档 4.1 至 4.8 全部可用；系统设置四项保存生效。

### 阶段 6：联调、测试与上线

| 任务 | 内容 | 依赖 |
|---|---|---|
| P6-01 | 三端联调：移动端、后台、签署页 | 阶段 3、4、5 |
| P6-02 | 单元测试、集成测试、E2E 测试补齐 | P6-01 |
| P6-03 | 安全测试：越权、成本泄露、签署码、上传、注入 | P6-02 |
| P6-04 | 性能测试：5000 条导入、列表查询、并发签署 | P6-02 |
| P6-05 | 数据迁移演练（如有历史数据） | P6-02 |
| P6-06 | UAT 与需求文档验收清单逐项签字 | P6-03、P6-04 |
| P6-07 | 生产部署、监控、备份、回滚演练 | P6-06 |
| P6-08 | 管理员与业务员培训、交付文档 | P6-07 |

**阶段门禁**：P0/P1 缺陷清零，UAT 通过，备份恢复演练成功，生产监控可用。

### 6.1 里程碑

| 里程碑 | 标志 |
|---|---|
| M0 方案冻结 | 需求、架构、数据库、接口、UI、环境全部评审通过 |
| M1 基础可用 | 注册、审核、登录、实名、权限、日志闭环 |
| M2 线索到客户 | 导入、分配、认领、客户跟进闭环 |
| M3 报价到合同 | 报价、合同、双方签署、作废闭环 |
| M4 移动端完整 | 移动端全部页面与 P4 验收通过 |
| M5 后台完整 | 后台全部页面与 P5 验收通过 |
| M6 正式上线 | UAT、安全、性能、部署、培训全部完成 |

---

## 7. 测试计划

### 7.1 测试分层

| 类型 | 范围 | 工具 |
|---|---|---|
| 单元测试 | 金额计算、状态机、单号、导入清洗、权限判断 | JUnit 5 |
| 集成测试 | API + MySQL + Redis + 文件存储 | Spring Boot Test + Testcontainers |
| 前端组件测试 | 报价金额面板、表单校验、状态标签 | Vitest |
| E2E 测试 | 移动端主流程、后台主流程、签署链接 | Playwright |
| 安全测试 | 越权、签名、限流、上传、XSS/SQL 注入 | 手工 + 自动化脚本 |
| 性能测试 | 列表、导入、并发签署 | JMeter 或 k6 |

### 7.2 重点测试用例

1. 报价：优惠上限、成本高于售价、停用商品、负数数量、重复商品累加、自行购买服务不计总额。
2. 合同：无报价生成合同、重复签署、并发签署、作废后客户回退、作废后业绩不计。
3. 签署链接：错误合同号、错误签署码、已签署、已作废、过期、重复提交。
4. 数据权限：业务员 A 访问业务员 B 的客户/报价/合同/待办，全部返回 403。
5. 商品：后台停用后移动端列表与选品页立即不可见;后台改价后新报价使用新价，历史报价/合同不变。
6. 线索导入：信用代码重复、空名称、空地址、地址缺区县、区县简称、文件内重复、超量文件。
7. 账号：待审核登录被拒、冻结立即失效、拒绝后可重新注册、最后一个管理员不可删除。
8. 系统设置：Webhook 格式校验、测试发送、推送时间、公司信息带入单据、模板与解析一致。
9. 待办：跨天清理、完成/取消完成、今日/明日计数、自然语言时间。
10. 地图：无 Key/超配额降级、选点回填、逆地理编码失败提示。

### 7.3 需求验收

直接使用需求文档第 12 章验收清单，按 12.1 移动端、12.2 后台、12.3 跨端逐项执行并留档。UAT 必须由业务方、产品、开发、测试共同签字。

---

## 8. 部署与运维

### 8.1 部署拓扑

- 单台应用服务器起步，Docker Compose 编排 Nginx、backend、MySQL、Redis、MinIO。
- 数据量或并发增长后，MySQL 与 Redis 可独立部署，backend 水平扩容。
- Nginx 统一入口：
  - `/` → 移动端静态资源；
  - `/admin` → 后台静态资源；
  - `/sign` → 签署页；
  - `/api` → 后端服务。

### 8.2 配置管理

| 配置 | 说明 |
|---|---|
| 数据库连接 | 环境变量注入，禁止提交到仓库 |
| Redis | 地址、密码、库号 |
| JWT 密钥 | 至少 256 位随机值，定期轮换 |
| 身份证加密密钥 | 独立密钥，放密钥管理或环境变量 |
| 腾讯地图 Key | 前端 Key 限制域名，服务端 Key 仅后端使用 |
| 短信/实名 | 服务商 AppKey、模板 ID |
| 企微机器人 | 系统设置内配置，加密存储 |
| 对象存储 | Endpoint、Bucket、AccessKey |

### 8.3 发布流程

1. 合并到主分支触发 CI：后端测试、前端构建、镜像构建。
2. 自动部署 staging，执行数据库迁移与冒烟测试。
3. 生产发布需人工审批，先备份数据库，再滚动更新。
4. 发布后检查健康接口、登录、报价、合同关键链路。
5. 失败时按回滚预案恢复上一版本镜像与数据库备份。

### 8.4 监控与备份

- 健康检查：Spring Actuator `/actuator/health`。
- 日志：应用日志按天切割，保留不少于 30 天；错误日志单独告警。
- 监控：接口错误率、响应时间、数据库连接、Redis 命中、磁盘、MinIO 容量。
- 备份：MySQL 每日全量备份 + binlog；MinIO 每日增量备份；每季度做恢复演练。
- 安全：HTTPS、强制密码策略、登录限流、签署接口限流、上传文件类型与大小限制。

---

## 9. 风险与应对

| 风险 | 影响 | 应对 |
|---|---|---|
| 手写签名法律效力不足 | 合同纠纷时举证困难 | 本期按需求做 Canvas 签名；上线前由法务确认，必要时接第三方电子签平台 |
| 业务员删除导致数据归属丢失 | 客户/合同成为无主数据 | 删除前校验名下业务数据，要求先重分配；该规则需产品确认 |
| 成本价泄露 | 商业信息外泄 | 后端 DTO 分级，公开签署页与长图不返回成本；接口测试覆盖 |
| 腾讯地图 Key 配额或域名限制 | 地图不可用 | 申请正式 Key、配置域名白名单、配额监控、失败降级提示 |
| 企微机器人推送失败 | 待办提醒缺失 | 记录推送结果、失败重试、后台展示最近状态 |
| 线索数据质量差 | 导入可用率低 | 预览与异常明细、地址字典、清洗规则、允许人工修正 |
| 并发签署或重复提交 | 合同状态错乱 | 乐观锁 + 状态机校验 + 幂等提示 |
| 单号并发生成冲突 | 报价/合同创建失败 | 数据库序列表原子更新 + 唯一索引 + 重试 |
| 移动端浏览器差异 | 签名、剪贴板、文件上传异常 | 真机矩阵测试，提供降级交互 |
| 日志“清空”与不可篡改冲突 | 审计缺失 | 改为归档隐藏，仅超级管理员可操作，保留原始记录 |
| 原型数据迁移错误 | 金额或状态不一致 | staging 双次演练、总量与金额核对、保留回滚点 |

---

## 10. 交付物与完成标准

### 10.1 交付物

1. 后端源码、前端源码、数据库迁移脚本。
2. OpenAPI 接口文档与接口示例。
3. 数据库 ER 图与字段说明。
4. 移动端、后台、签署页的可运行构建产物。
5. 单元、集成、E2E 测试代码与测试报告。
6. 部署手册、运维手册、回滚预案。
7. 数据迁移脚本与迁移报告（如有历史数据）。
8. UAT 记录与验收签字。
9. 管理员与业务员操作说明。

### 10.2 完成标准

- 需求文档第 12 章验收清单全部通过。
- D-01 至 D-10 全部落实，无收款/安装残留入口。
- 业务员数据隔离、客户签署链接、成本隐藏通过安全测试。
- 报价、合同、看板金额口径一致。
- 5000 条线索导入与常用列表查询满足性能要求。
- 生产环境完成备份恢复演练与回滚演练。
- 无 P0/P1 缺陷，P2 缺陷有明确处理计划。

---

## 附录 A：需求追踪矩阵

| 需求范围 | 前端模块 | 后端模块 | 主要验证 |
|---|---|---|---|
| 登录、注册、实名、登录态（3.1） | 移动端登录/实名 | AuthService、UserService | 注册审核、自动登录、冻结失效 |
| 工作台（3.2） | 移动端首页 | HomeService | 统计卡与跳转 |
| 客户管理（3.3） | 客户列表/详情/新建 | CustomerService | 搜索、同名、跟进、放弃 |
| 商品查看（3.4） | 商品页 | ProductService | 搜索、停用过滤 |
| 报价管理（3.5） | 报价列表/新建/选品/历史 | QuoteService、QuoteCalculator | 金额、优惠、修改历史、长图 |
| 合同与签署（3.6） | 合同列表/详情/签署页 | ContractService、SignService | 状态流转、链接校验、作废 |
| 待办（3.7） | 待办页 | TodoService | 筛选、完成、跨天清理 |
| 公海线索（3.8） | 线索页 | LeadService | 搜索、认领转客户 |
| 地图（3.9） | 地图页 | MapService、GeoService | 标记、选点、路线 |
| 我的（3.10） | 我的页 | UserService | 改密码、换手机号 |
| 后台看板（4.2） | 看板 | DashboardService | 指标与业绩 |
| 后台线索（4.3） | 线索页 | LeadService、ImportService | 导入、分配 |
| 后台客户（4.4） | 客户页 | CustomerService | 详情、重分配 |
| 后台商品（4.5） | 商品页 | ProductService | 分组、排序、改价、上下架 |
| 后台账号（4.6） | 账号页 | UserService | 审核、冻结、管理员 |
| 后台日志（4.7） | 日志页 | LogService | 筛选、归档 |
| 后台设置（4.8） | 设置页 | SettingService、PushJob、NavService | 四项配置、测试发送、模板 |

## 附录 B：实现顺序速览

```
基础平台
  └─ 商品 ──┐
  └─ 线索 ──┼─ 客户 ── 报价 ── 合同/签署 ── 业绩看板
  └─ 账号 ──┘        │
                    └─ 待办 / 工作台 / 地图
                              │
                         系统设置 / 日志 / 上线
```
