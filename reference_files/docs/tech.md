# tech.md — 智选报价云技术规范

| 项目 | 内容 |
| --- | --- |
| 文档版本 | v1.5 |
| 编写日期 | 2026-12-04 |
| 文档定位 | 技术实现与代码约束的唯一依据 |
| 关联文档 | `spec.md`（产品行为）、`schema.md`（数据与接口）、`tasks.md`（任务）、`agent.md`（协作规则） |

> 效力说明：本文件把技术栈、目录、命名、组件拆分、状态管理、接口契约、错误处理、测试要求"写死"。未经评审，不得替换技术、引入同类库或改变目录约定。

---

## 1. 技术栈定稿

### 1.1 版本基线

| 层 | 技术 | 锁定版本 | 用途 |
| --- | --- | --- | --- |
| 运行时 | JDK | 17 (LTS) | 后端 |
| 运行时 | Node.js | 20 LTS | 前端构建 |
| 运行时 | Python | 3.11 | AI 服务 |
| 框架 | Spring Boot | 3.5.5 | 业务服务 |
| 框架 | Spring MVC + Validation | 随 Boot | REST 与参数校验 |
| ORM | MyBatis-Plus | 3.5.12 | 数据访问 |
| 驱动 | MySQL Connector/J | 随 Boot | MySQL |
| 缓存 | Spring Data Redis (Lettuce) | 随 Boot | 缓存/验证码/限流 |
| 消息 | Spring AMQP | 随 Boot | RabbitMQ |
| 认证 | jjwt | 0.12.6 | JWT |
| 密码 | spring-security-crypto | 随 Boot | BCrypt（不引入完整 Spring Security） |
| Excel | EasyExcel | 4.0.3 | 导入/导出 |
| Excel | Apache POI | 5.2.4 | 模板/复杂样式 |
| PDF | OpenPDF | 2.0.3 | 报价单 PDF |
| 对象存储 | MinIO Java SDK | 8.5.12 | 图片/文件 |
| API 文档 | springdoc-openapi | 2.8.x | Swagger UI |
| 工具 | Lombok | 1.18.34 | 简化 POJO |
| 前端框架 | Vue | 3.4.x | Composition API |
| 语言 | TypeScript | 5.5.x | 前端类型 |
| 构建 | Vite | 5.4.x | 开发/构建 |
| 状态 | Pinia | 2.2.x | 全局状态 |
| 路由 | Vue Router | 4.4.x | 路由与守卫 |
| UI | Element Plus | 2.8.x | 中后台组件 |
| 图表 | ECharts | 5.5.x | 大屏/统计 |
| 3D | Three.js | 0.169.x | 登录/首页视觉 |
| 动画 | GSAP | 3.12.x | 滚动/数字动效 |
| 请求 | Axios | 1.7.x | HTTP |
| 样式 | Sass (SCSS) | 1.79.x | 设计 Token 与样式 |
| 日期 | dayjs | 1.11.x | 日期格式化 |
| 前端测试 | Vitest + Vue Test Utils | 2.1.x / 2.4.x | 单测 |
| AI 框架 | FastAPI | 0.115.x | AI 服务 |
| AI 服务器 | Uvicorn | 0.32.x | 1 worker |
| 编排 | LangChain / LangGraph | 0.3.x / 0.2.x | RAG/Agent |
| 向量客户端 | qdrant-client | 1.12.x | Qdrant |
| 校验 | Pydantic | 2.9.x | 结构化输出 |
| HTTP | httpx | 0.27.x | 异步调用云端 |
| 分词 | jieba | 0.42.1 | 中文稀疏检索 |
| 稀疏检索 | rank-bm25 | 0.2.2 | BM25 |
| 数据库驱动 | PyMySQL | 1.1.x | ai_* 表 |
| Python 测试 | pytest / pytest-asyncio | 8.3.x / 0.24.x | 单测 |
| Python 规范 | Ruff / Black | 0.6.x / 24.8.x | 静态检查/格式化 |
| 容器 | Docker / Compose | 27.x / v2 | 部署 |
| 反向代理 | Nginx | 1.27-alpine | 静态资源/SSE |
| 数据库 | MySQL | 8.4 | 主库 |
| 缓存 | Redis | 7.4-alpine | 缓存 |
| 消息 | RabbitMQ | 3.13-management-alpine | 延迟/事件 |
| 向量库 | Qdrant | 1.12.x | 混合检索 |
| 对象存储 | MinIO | cgr.dev/chainguard/minio:latest | 文件；官方 `minio/minio` 已从 Docker Hub/Quay 下架，改用 Chainguard 源码构建镜像 |
| 操作系统 | Ubuntu | 22.04 LTS | 2C4G 服务器 |

版本规则：

1. 主版本不可擅自升级；补丁版本升级需跑完整测试。
2. 依赖版本统一写在 `pom.xml` / `package.json` / `requirements.txt`，禁止散落在代码中。
3. 版本冲突时以 Spring Boot BOM 管理的版本为准。

### 1.2 明确不用什么

| 类别 | 禁用 | 原因 / 替代 |
| --- | --- | --- |
| 前端状态 | Redux、Vuex | 使用 Pinia |
| 前端组件 | class 组件、Options API | 统一 `<script setup lang="ts">` + Composition API |
| 前端样式 | Tailwind、CSS-in-JS | Element Plus + SCSS 设计 Token，避免双样式体系 |
| 前端工具 | jQuery、moment.js | 原生 API + dayjs |
| 前端数据 | 组件内直接 `axios` | 统一走 `src/api/*.ts` |
| 前端类型 | `any`、无理由 `@ts-ignore` | 定义 `src/types` 类型；边界处用 `unknown` + 收窄 |
| 前端模板 | 未消毒的 `v-html` | 默认不用；必需时先经过 DOMPurify（需评审） |
| 后端 ORM | JPA / Hibernate | MyBatis-Plus |
| 后端安全 | 完整 Spring Security | JWT 拦截器 + BCrypt；避免过滤链复杂度 |
| 后端注入 | 字段注入 `@Autowired` 到字段 | 构造器注入（Lombok `@RequiredArgsConstructor`） |
| 后端日志 | `System.out` / `printStackTrace` | SLF4J |
| 数据库 | 物理外键、触发器、存储过程 | 应用层保证；迁移与导入更简单 |
| 数据库 | 字符串拼接 SQL | MyBatis 参数绑定 |
| 接口 | 直接返回 Entity | 统一返回 VO/DTO |
| AI | 本地大模型、本地 BGE-M3 | 云端 API |
| AI | Milvus、FAISS、Elasticsearch | Qdrant |
| AI | 同步 `requests` 阻塞调用 | httpx 异步 |
| AI | 直接写业务表 | 只读写 `ai_*` 表；商品通过 MQ 事件同步 |
| 架构 | Spring Cloud、Nacos、Gateway | 单体分模块 + Nginx |
| 架构 | Kubernetes | Docker Compose |
| 架构 | MongoDB、Prometheus/Grafana | MySQL JSON + Actuator + 日志 |

> 特别说明：用户举例中的 React/Prisma/SQLite 不适用于本项目；本项目前端为 Vue3 + TypeScript，后端为 Java + MySQL，AI 为 Python + Qdrant。以本文件为准。

---

## 2. 目录结构约定

```text
D:\codetest\system\
├── reference_files\                  # 参考资料与项目规范
│   ├── code\                         # 原项目源码，只读，禁止修改
│   └── docs\                         # 项目规范（本目录）
│       ├── spec.md
│       ├── tech.md
│       ├── schema.md
│       ├── tasks.md
│       ├── agent.md
│       └── 开发文档.md
├── README.md                         # 项目说明，随功能持续维护
├── .gitignore                        # 忽略规则，修改前需用户审核
├── backend\                          # Java 业务服务
│   ├── pom.xml
│   └── src\
│       ├── main\java\com\smartquote\
│       │   ├── SmartQuoteApplication.java
│       │   ├── common\
│       │   │   ├── result\           # Result、PageResult
│       │   │   ├── exception\        # BizException、ErrorCode、GlobalExceptionHandler
│       │   │   ├── constant\         # 常量
│       │   │   └── util\             # 金额、日期、脱敏
│       │   ├── config\               # MyBatis-Plus、Redis、RabbitMQ、MinIO、CORS、Jackson
│       │   ├── security\             # JWT、登录拦截器、权限注解、当前用户
│       │   ├── module\
│       │   │   ├── auth\             # controller/service/dto/vo
│       │   │   ├── product\          # controller/service/mapper/entity/dto/vo
│       │   │   ├── customer\
│       │   │   ├── quotation\
│       │   │   ├── approval\
│       │   │   ├── order\
│       │   │   ├── dashboard\
│       │   │   ├── file\
│       │   │   └── system\
│       │   ├── mq\                   # 生产者、消费者、事件 DTO
│       │   └── job\                  # 定时补偿任务
│       └── main\resources\
│           ├── application.yml
│           ├── application-prod.yml
│           ├── mapper\               # 复杂 SQL 的 XML
│           └── template\             # Excel/PDF 模板
├── ai-service\                       # Python AI 服务
│   ├── app\
│   │   ├── main.py
│   │   ├── core\                     # config、logging、security
│   │   ├── api\                      # chat、kb、eval、deps
│   │   ├── graph\                    # state、builder、nodes/
│   │   ├── rag\                      # chunker、embedding、sparse、retriever、fusion、rerank
│   │   ├── clients\                  # llm、embedding、rerank
│   │   ├── repository\               # ai_* 表访问
│   │   └── schemas\                  # chat、plan、kb、eval
│   ├── scripts\                      # init_kb、run_eval、mineru_convert
│   ├── tests\
│   ├── requirements.txt
│   └── Dockerfile
├── frontend\
│   ├── src\
│   │   ├── main.ts
│   │   ├── App.vue
│   │   ├── api\                      # request.ts + 按模块
│   │   ├── components\
│   │   │   ├── base\                 # 无业务的基础组件
│   │   │   └── business\             # 跨页面业务组件
│   │   ├── composables\              # useXxx.ts
│   │   ├── layouts\                  # AuthLayout、AdminLayout、BlankLayout
│   │   ├── router\                   # routes.ts、guards.ts、index.ts
│   │   ├── stores\                   # auth、permission、notification、dict
│   │   ├── styles\                   # tokens.scss、global.scss、element.scss
│   │   ├── types\                    # 全局类型
│   │   ├── utils\                    # money、date、validators、download
│   │   └── views\
│   │       ├── login\index.vue
│   │       ├── home\index.vue
│   │       ├── select\index.vue
│   │       ├── quotation\list\index.vue
│   │       ├── quotation\edit\index.vue
│   │       ├── quotation\compare\index.vue
│   │       ├── approval\index.vue
│   │       ├── customer\index.vue
│   │       ├── order\index.vue
│   │       ├── screen\index.vue
│   │       ├── admin\products\index.vue
│   │       ├── admin\kb\index.vue
│   │       ├── admin\users\index.vue
│   │       └── share\index.vue
│   ├── package.json
│   ├── tsconfig.json
│   ├── vite.config.ts
│   └── Dockerfile
└── docker\
    ├── docker-compose.yml
    ├── .env.example
    ├── README.md
    ├── mysql\
    │   ├── conf.d\my.cnf
    │   └── init\01-init.sql
    └── rabbitmq\enabled_plugins
```

目录规则：

1. 每个业务模块内部按 `controller / service / mapper / entity / dto / vo` 分层；模块之间不直接引用 Mapper。
2. 页面入口统一为 `views/<模块>/<页面>/index.vue`；页面私有组件放同级 `components/`。
3. 跨页面复用的业务组件放 `src/components/business/`；无业务语义的放 `src/components/base/`。
4. 全局类型放 `src/types/`；模块类型可放模块目录，但必须在 `types` 中汇总导出。
5. 禁止在 `views` 中直接写 `axios`、拼接 URL、处理 Token。

---

## 3. 命名规范

### 3.1 通用

| 对象 | 规范 | 示例 |
| --- | --- | --- |
| 类/组件/类型 | PascalCase | `QuotationService`、`QuotationEditView` |
| 方法/函数/变量 | camelCase（Java/TS）；snake_case（Python） | `calculateTotal`、`parse_intent` |
| 常量 | UPPER_SNAKE_CASE | `MAX_PAGE_SIZE` |
| 布尔 | `is/has/can` 前缀 | `isEditable`、`hasPermission` |
| 数据库表/字段 | snake_case | `quotation_item`、`final_amount` |
| REST 路径 | 复数名词 + kebab-case | `/quotations/{id}/submit-approval` |
| JSON 字段 | camelCase | `finalAmount`、`createdAt` |
| 枚举值 | UPPER_SNAKE_CASE | `PENDING`、`APPROVED` |

### 3.2 Java

- 包名：`com.smartquote.<layer>.<module>`，全小写。
- Controller：`XxxController`；Service：`XxxService` / `XxxServiceImpl`；Mapper：`XxxMapper`。
- Entity：与表名对应 PascalCase，如 `Quotation`、`ProductPriceTier`。
- 请求对象：`XxxSaveReq`、`XxxQueryReq`；响应对象：`XxxVO`、`XxxDetailVO`。
- 转换器：`XxxConverter`，只做 Entity ↔ DTO/VO，不写业务。
- 不允许 `I` 前缀接口、`*Impl` 以外的实现类命名。
- Mapper XML 仅用于多表/复杂 SQL；单表 CRUD 用 MyBatis-Plus。

### 3.3 Python

- 模块/包：snake_case；类：PascalCase。
- Pydantic：`XxxRequest`、`XxxResponse`、`XxxState`。
- 节点函数：`parse_intent`、`retrieve`、`compose_plan`，与 LangGraph 节点名一致。
- 常量：UPPER_SNAKE_CASE；私有函数：`_helper`。
- 禁止在路由函数中写业务编排，必须下沉到 `graph/` 或 `rag/`。

### 3.4 Vue / TypeScript

- 页面入口：`index.vue`；页面私有组件：PascalCase，如 `QuotationItemTable.vue`。
- 组合式函数：`useXxx.ts`，返回对象而不是数组。
- Store：`useAuthStore`、`usePermissionStore`，文件名 `auth.ts`、`permission.ts`。
- API：`src/api/quotation.ts` 导出 `quotationApi` 对象，方法名与后端动作一致。
- 事件：`emit('update:modelValue')`；自定义事件用 kebab-case。
- CSS：kebab-case；BEM 可选，如 `.quotation-card__title`；必须 `scoped`，全局样式只放 `styles/`。

### 3.5 数据库

- 表：单数 snake_case；关联表用 `a_b`。
- 主键：`id`；外键：`<实体>_id`。
- 时间：`created_at`、`updated_at`、`deleted_at`（如需要）。
- 索引：`idx_<table>_<fields>`；唯一索引：`uk_<table>_<fields>`。
- 布尔：`status`、`read_flag`、`deleted`，用 `TINYINT`，不用 MySQL `BOOLEAN`。

---

## 4. 组件拆分与代码约束

### 4.1 组件分层

| 类型 | 位置 | 职责 | 是否允许请求 API |
| --- | --- | --- | --- |
| 页面容器 | `views/**/index.vue` | 路由参数、数据加载、布局编排 | 允许（通过 api 模块） |
| 页面区块 | `views/**/components/*.vue` | 展示与交互，接收 props/emit | 不允许直接请求 |
| 业务组件 | `components/business/` | 跨页面复用（报价明细表、审批时间线） | 不允许直接请求 |
| 基础组件 | `components/base/` | 纯 UI（金额、状态标签、空态） | 不允许 |
| 组合式函数 | `composables/` | 复用状态与逻辑 | 允许调用 api 模块 |

### 4.2 硬性行数限制

| 对象 | 上限 | 超出处理 |
| --- | --- | --- |
| `.vue` 单文件（template+script+style） | 300 行 | 拆页面区块或组合式函数 |
| `<template>` | 120 行 | 拆子组件 |
| `<script setup>` | 180 行 | 抽 composable / 子组件 |
| `<style scoped>` | 100 行 | 抽 SCSS 文件或复用 Token |
| 单个 TS/Java/Python 文件 | 400 行 | 按职责拆分 |
| 单个函数/方法 | 50 行 | 提取私有方法 |
| 函数参数 | 4 个 | 改为对象参数 |
| 嵌套层级 | 3 层 | 提前 return / 提取 |
| 圈复杂度 | 10 | 拆分条件或策略表 |

### 4.3 编码规则

1. 组件只做"展示 + 事件"，业务计算放 Service/Composable。
2. 模板中禁止写复杂表达式；用 `computed` 或格式化函数。
3. 禁止超过 3 个连续 `v-if/v-else-if`；用状态映射或组件切换。
4. 禁止魔法数字/字符串；提取常量或枚举。
5. 禁止复制粘贴请求逻辑；统一封装 API。
6. 单个函数只做一件事；命名体现意图，不用 `handleData`、`doSomething`。
7. 注释使用中文，解释"为什么"而非"是什么"；公共方法必须有 JSDoc/JavaDoc。
8. 异常不得吞掉；至少记录日志并转换为统一错误。
9. 不允许提交调试代码、`console.log`、断点、临时注释。
10. 不允许在代码中硬编码密钥、密码、服务器地址。

---

## 5. 状态管理规范

### 5.1 状态放置

| 状态 | 放置位置 | 说明 |
| --- | --- | --- |
| Token、当前用户、角色 | `useAuthStore` + localStorage（仅 token） | 刷新后调用 `/auth/me` 恢复 |
| 菜单、按钮权限码 | `usePermissionStore` | 登录后加载一次 |
| 通知未读数 | `useNotificationStore` | MVP 60 秒轮询；二期 SSE |
| 字典（单位、等级、阶段） | `useDictStore` | 内存缓存，登录后加载 |
| 列表筛选/分页 | URL query | 可分享、可刷新 |
| 页面数据/loading/error | 页面组件或 composable | 不放进全局 store |
| 表单输入/校验 | 组件本地 | 不放进全局 store |
| AI 会话消息 | 页面本地 + 服务端 | 不跨页面共享 |

### 5.2 规则

1. 全局 store 只存跨页面共享状态；页面私有的服务端数据不得复制进 store。
2. Store 的异步逻辑写在 actions 中；组件调用 action，不直接改 state。
3. 禁止 store 之间循环依赖；共享逻辑下沉到 composable。
4. 只持久化 Token；不持久化用户资料、权限、业务数据。
5. 路由守卫只做认证与角色判断；具体数据权限由后端校验。
6. 筛选条件、页码、排序写入 URL，返回页面时恢复。
7. 组件 props 不超过 2 层传递；更深层用 provide/inject 或组合式函数。
8. 只读角色 `OBSERVER` 由 Java `AuthInterceptor` 统一拦截非 GET/HEAD/OPTIONS 请求（登出除外），AI 服务写接口使用 `require_write_permission` 拒绝；前端同步隐藏该角色的写操作入口。

---

## 6. 接口契约

### 6.1 路径与认证

- 业务接口前缀：`/api/v1`；AI 接口前缀：`/ai-api/v1`。
- 认证：`Authorization: Bearer <token>`。
- 内容类型：`application/json`；文件上传 `multipart/form-data`。
- 时间格式：`yyyy-MM-dd HH:mm:ss`；日期：`yyyy-MM-dd`；时区 `Asia/Shanghai`。
- ID：JSON number；金额：JSON number（最多 2 位小数）。
- 金额权威计算在后端；前端预览用"整数分"计算，禁止浮点累加。

### 6.2 统一响应

```json
{
  "code": 1,
  "msg": "success",
  "data": {},
  "traceId": "a1b2c3d4"
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | number | `1` 成功；其他为业务错误码 |
| `msg` | string | 可直接展示的中文提示 |
| `data` | any | 成功数据；失败为 `null` |
| `traceId` | string | 链路 ID，便于排查 |

分页响应：

```json
{
  "code": 1,
  "msg": "success",
  "data": {
    "records": [],
    "total": 0,
    "page": 1,
    "size": 10,
    "pages": 0
  },
  "traceId": "a1b2c3d4"
}
```

### 6.3 错误码

| HTTP | code | 含义 | 前端处理 |
| --- | --- | --- | --- |
| 200 | 1 | 成功 | 正常 |
| 400 | 40001 | 参数校验失败 | 字段级提示 |
| 401 | 40101 | 未登录/Token 失效 | 清登录态，跳登录 |
| 403 | 40301 | 无权限 | 403 提示 |
| 404 | 40401 | 资源不存在 | 404 提示 |
| 409 | 40901 | 唯一性冲突 | 提示具体重复项 |
| 409 | 40902 | 状态冲突/并发冲突 | 提示刷新 |
| 413 | 41301 | 文件过大 | 提示大小限制 |
| 415 | 41501 | 文件类型不支持 | 提示支持格式 |
| 429 | 42901 | 限流 | 提示稍后再试 |
| 500 | 50001 | 服务异常 | 通用错误 + traceId |
| 503 | 50301 | AI 服务不可用 | 降级提示 |
| 504 | 50401 | AI 超时 | 重试/降级 |

### 6.4 分页、排序、筛选

- `page` 从 1 开始，默认 1；`size` 默认 10，最大 100。
- 排序：`sort=createdAt,desc`；只允许白名单字段。
- 筛选参数使用 camelCase；空字符串视为未传。
- 列表接口必须分页，禁止全量返回。

### 6.5 幂等与并发

- 写操作通过状态机校验保证幂等；重复提交返回 `40902`。
- 报价更新请求携带 `expectedUpdatedAt`；与数据库不一致时返回 `40902`，前端提示刷新。
- 审批通过/驳回使用任务状态条件更新（`WHERE action='PENDING'`），防止重复审批。
- 转订单使用报价状态条件更新，防止重复转单。

### 6.6 文件上传与下载

- 图片：jpg/jpeg/png/webp，≤ 5MB。
- Excel：xlsx/xls，≤ 10MB。
- 文档：pdf/docx/md/txt，≤ 20MB。
- 上传后返回 `{fileId, url, name, size}`；URL 由 MinIO 提供。
- 下载响应设置 `Content-Disposition`，前端从响应头解析文件名。
- 文件名必须 URL 编码，兼容中文。

### 6.7 SSE 协议

AI 对话使用 `text/event-stream`：

```text
event: stage
data: {"stage":"parse","text":"正在理解您的需求..."}

event: delta
data: {"text":"根据 200 人规模"}

event: plan
data: {"conversationId":12,"messageId":38,"items":[],"totalAmount":495000}

event: error
data: {"code":50401,"msg":"AI 响应超时","retryable":true}

event: done
data: {"conversationId":12,"messageId":38}
```

规则：

- 心跳每 15 秒发送 `event: heartbeat`。
- 明确需求优先用规则解析槽位，模糊需求保留 LLM 解析；dense 与 BM25 并行召回后执行 RRF/Rerank。
- 首个 `delta` 必须是由真实检索证据生成的推荐说明；结构化方案 LLM 超过 10 秒时沿用规则推荐并标记 `ruleBased`，不得以 stage/heartbeat 冒充首字。
- 总时长上限 60 秒；超时发送 `error` 后关闭。
- Nginx 必须 `proxy_buffering off`、`X-Accel-Buffering: no`。
- 前端使用 `fetch` + `ReadableStream` 读取，以便携带 Authorization 头；不用 `EventSource`。
- 断线不自动重放，前端提供"重新生成"。

---

## 7. 错误处理统一方式

### 7.1 后端

1. 自定义 `BizException extends RuntimeException`，携带 `ErrorCode` 与可展示消息。
2. `GlobalExceptionHandler` 使用 `@RestControllerAdvice` 统一处理：
   - `BizException` → 对应 HTTP 状态 + 业务码；
   - `MethodArgumentNotValidException` / `ConstraintViolationException` → `40001` + 字段错误列表；
   - `MaxUploadSizeExceededException` → `41301`；
   - 其他 `Exception` → `50001`，记录完整堆栈，返回 traceId。
3. 不向客户端返回堆栈、SQL、类名。
4. 4xx 记录 warn；5xx 记录 error。
5. 所有请求通过 MDC 注入 `traceId`，响应头返回 `X-Trace-Id`。
6. Controller 不写 try/catch；业务异常在 Service 抛出。
7. 第三方调用（MinIO/MQ/云端）失败必须转换为业务异常或记录后重试，不静默。

### 7.2 前端

1. `src/api/request.ts` 创建 Axios 实例：
   - 请求拦截：注入 Token、`X-Request-Id`；
   - 响应拦截：`code !== 1` 转为 `ApiError`；
   - 401：清空登录态，跳转 `/login?redirect=...`；
   - 403：跳 403 页面或提示；
   - 429：提示限流；
   - 5xx：统一提示 + traceId；
   - 网络错误：提示"网络异常，请检查连接"。
2. 业务代码只捕获需要特殊处理的错误；其余交给全局提示。
3. 文件下载失败：若响应是 JSON 错误，解析并提示，不生成空文件。
4. 页面级 `onErrorCaptured` 捕获渲染异常，展示错误卡片，不让整页白屏。
5. 重试策略：仅 GET 请求在网络错误/5xx 时重试 1 次；401/403/400 不重试。
6. 请求取消：搜索、筛选使用 `AbortController`，避免旧响应覆盖新结果。
7. 错误提示文案必须用户可读，不出现英文异常类名。

### 7.3 AI 服务

1. 云端调用统一封装，连接超时 5 秒、总超时 60 秒、重试 1 次。
2. LLM 输出必须通过 Pydantic 校验；失败重试一次，仍失败返回 `error` 事件。
3. 检索为空时返回明确说明，不让模型自由发挥。
4. 所有异常记录 `conversation_id`、阶段、耗时，不记录完整敏感文本。
5. 服务不可用返回 `50301`，前端降级。

---

## 8. 表单与校验规范

### 8.1 统一方式

- 前端：Element Plus `el-form` + `FormRules`，规则集中在 `src/utils/validators.ts`。
- 后端：Bean Validation（`@NotBlank`、`@Size`、`@Min`、`@DecimalMin` 等），作为最终防线。
- 前端校验用于体验，后端校验用于安全；两边规则必须一致。
- 提交前先 `formRef.validate()`；失败滚动到第一个错误字段。
- 服务端字段错误按字段名回填到表单。
- 输入统一 `trim`；金额/数量使用 `el-input-number` 或受控输入。

### 8.2 规则表

| 字段 | 规则 |
| --- | --- |
| 用户名 | 4–32 位，字母/数字/下划线，唯一 |
| 密码 | 8–32 位，至少包含字母和数字 |
| 姓名 | 2–32 个字符 |
| 手机号 | `^1[3-9]\d{9}$` |
| 客户名称 | 2–128 个字符，与电话组合唯一 |
| 商品编码 | 2–64 位，大写字母/数字/中划线，唯一 |
| 商品名称 | 2–128 个字符 |
| 数量 | 1–9999，且满足 min/max |
| 阶梯价区间 | `min >= 1`，`max` 为空或 `max >= min`，区间不重叠 |
| 折扣率 | 0.700–1.000，3 位小数 |
| 税率 | 0.000–0.300，3 位小数 |
| 报价标题 | 2–64 个字符 |
| 驳回意见 | 5–512 个字符 |
| 分享有效期 | 1–720 小时 |
| 分享次数 | 1–10000 |

### 8.3 提示

- 必填、格式、长度、范围分别给出具体提示，禁止只提示"输入有误"。
- 异步唯一性校验加 300ms 防抖；提交时后端再校验一次。
- 危险操作（删除、转订单、提交审批）使用二次确认弹窗。

---

## 9. 测试规范

### 9.1 是否写单元测试

**写，且核心逻辑必须写。** 不追求 100% 覆盖率，但以下必须覆盖：

| 层 | 必测内容 | 工具 |
| --- | --- | --- |
| 后端 | 报价算价（阶梯价/折扣/税/舍入）、折扣审批策略、状态机、JWT、权限归属 | JUnit 5 + Mockito + AssertJ |
| 后端 | 登录、创建报价、提交审批、转订单（集成） | `@SpringBootTest` + MySQL 测试库 |
| AI | RRF 融合、Pydantic 方案校验、槽位解析（Mock LLM）、检索降级 | pytest + pytest-asyncio + respx |
| 前端 | 金额格式化、校验器、报价算价 composable、状态标签 | Vitest + Vue Test Utils |

不要求：

- 纯展示组件快照测试；
- 每个页面 E2E（MVP 阶段）；
- 第三方库本身的测试。

### 9.2 覆盖率要求

- 后端核心模块（quotation/approval）行覆盖率 ≥ 60%；
- AI 核心模块（rag/graph）行覆盖率 ≥ 50%；
- 前端 `utils/`、`composables/` 行覆盖率 ≥ 50%；
- 覆盖率不达标不得标记任务完成。

### 9.3 测试命令

```bash
# 后端
cd backend && mvn -q test

# AI
cd ai-service && pytest -q

# 前端
cd frontend && npm run test:unit

# 静态检查
cd frontend && npm run lint
cd ai-service && ruff check . && black --check .
```

### 9.4 集成测试

- 使用本地 Docker MySQL 8.4（`docker compose -f docker/docker-compose.yml up -d mysql`）。
- 不使用 H2 替代 MySQL，避免 SQL 方言差异。
- 测试数据通过 Flyway/SQL 脚本初始化；每个测试事务回滚。
- 生产服务器不跑测试。

---

## 10. 代码风格与 Git 规范

### 10.1 格式化

| 语言 | 工具 | 规则 |
| --- | --- | --- |
| Java | IDE 默认 + 4 空格缩进 | 行宽 120，禁止通配符导入 |
| TypeScript/Vue | ESLint + Prettier | 单引号、无分号、2 空格缩进（与现有前端一致） |
| Python | Ruff + Black | 行宽 100，单引号/双引号由 Black 决定 |
| Markdown | Prettier | 表格对齐，代码块标注语言 |

### 10.2 Git

- 主分支：`main`；功能分支：`feat/<module>-<short>`；修复：`fix/<short>`；文档：`docs/<short>`。
- 提交信息：`type(scope): subject`，例如 `feat(quotation): 支持版本对比`。
- `type`：`feat`、`fix`、`docs`、`refactor`、`test`、`chore`。
- 每完成一个可验收功能，提交一次；不把无关改动混入同一提交。
- 提交前必须让用户审核：展示 `git status`、`git diff --stat`、拟提交文件与提交信息，得到明确同意后才执行 `git add/commit/push`。
- 修改 `.gitignore` 前，必须单独列出拟新增/删除的忽略项及原因，得到用户审核同意后才能修改。
- 禁止提交 `.env`、密钥、`node_modules`、`target`、`dist`、日志、临时文件、`reference_files/code/`。
- 禁止强推（`--force`）和未经确认直接推送 `main`。
- `README.md` 与 `.gitignore` 是受维护文件：README 随项目能力更新，`.gitignore` 按上述审核流程更新。
- 合并前必须：lint 通过、测试通过、自测核心路径、更新 `tasks.md`。

---

## 11. 构建与运行

### 11.1 本地开发

```bash
# 基础设施
cd docker && docker compose up -d mysql redis rabbitmq qdrant minio

# 后端
cd backend && mvn spring-boot:run

# AI
cd ai-service && uvicorn app.main:app --reload --port 8000

# 前端
cd frontend && npm run dev
```

### 11.2 生产构建

```bash
# 前端产物（服务器只托管 dist）
cd frontend && npm ci && npm run build

# 一键部署（八容器，含后端、AI 与前端 Nginx）
cd docker && docker compose up -d --build
```

2C4G 容器内存上限：MySQL 768m、Redis 192m、RabbitMQ 384m、MinIO 256m、Qdrant 384m、后端 576m、AI 768m、前端 64m，合计 3392m。应用端口由 `BACKEND_PORT` / `AI_PORT` / `FRONTEND_PORT` 覆盖；Nginx 配置位于 `frontend/nginx.conf`，SSE 已关闭代理缓冲。

### 11.3 环境变量

| 变量 | 使用方 | 说明 |
| --- | --- | --- |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | 后端 | MySQL |
| `REDIS_HOST` / `REDIS_PASSWORD` | 后端 | Redis |
| `MQ_HOST` / `MQ_USERNAME` / `MQ_PASSWORD` | 后端 | RabbitMQ |
| `MINIO_ENDPOINT` / `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` / `MINIO_BUCKET` | 后端 | 对象存储 |
| `JWT_SECRET` | 后端/AI | 共享密钥 |
| `JWT_EXPIRE_HOURS` | 后端 | 默认 8 |
| `LLM_BASE_URL` / `LLM_API_KEY` / `LLM_MODEL` | AI | 大模型 |
| `EMBEDDING_BASE_URL` / `EMBEDDING_API_KEY` / `EMBEDDING_MODEL` | AI | BGE-M3 |
| `RERANK_BASE_URL` / `RERANK_API_KEY` / `RERANK_MODEL` | AI | 精排 |
| `QDRANT_URL` / `QDRANT_COLLECTION` | AI | 向量库 |
| `AI_DB_DSN` | AI | ai_* 表 |
| `APPROVAL_REMIND_MINUTES` / `APPROVAL_TIMEOUT_MINUTES` | 后端 | 审批提醒/超时 |
| `BACKEND_PORT` / `AI_PORT` / `FRONTEND_PORT` | Compose | 应用宿主机端口 |
| `PIP_INDEX_URL` / `NPM_REGISTRY` | Docker 构建 | Python/Node 包镜像源 |

规则：

- 本地 `.env`；生产使用服务器环境变量或 `docker/.env`，文件权限 600。
- `.env.example` 只放占位符，不放真实密钥。
- 密钥每季度轮换；泄露立即失效并重建。

---

## 12. 依赖与变更管理

1. 新增依赖必须满足：现有技术无法解决、体积/内存可接受、维护活跃、License 兼容。
2. 新增依赖前先在 `tasks.md` 记录，并征求用户确认；不得静默引入。
3. 同类库只保留一个（如日期只用 dayjs，HTTP 只用 Axios/httpx）。
4. 不引入需要额外常驻服务的组件（除非明确评审通过）。
5. 技术栈变更属于"基础约定变更"，必须更新本文件、`schema.md`（如涉及）和 `agent.md`，并经用户确认。

---

## 13. 约束速查

- 2C4G 是硬约束，任何方案先算内存。
- AI 只做推荐，价格与权限由 Java 决定。
- 前端只展示，不权威计算金额。
- 所有写接口必须校验权限与数据归属。
- 所有页面必须有加载中、空数据、报错三态。
- `.vue` ≤ 300 行，函数 ≤ 50 行，参数 ≤ 4 个，嵌套 ≤ 3 层。
- 不确定先提问；不私自加依赖、不加表、不加接口、不换技术。

---

## 14. 变更记录

| 版本 | 日期 | 变更 |
| --- | --- | --- |
| v1.0 | 2026-12-04 | 首版定稿候选：锁定技术栈与版本、禁用项、目录、命名、组件/状态/接口/错误/测试规范 |
| v1.1 | 2026-12-07 | T72/T73 同步八容器生产部署、2C4G 内存上限、Nginx SSE 反代及应用端口/构建镜像源配置 |
| v1.2 | 2026-12-07 | T74 明确规则意图快速路径、dense/BM25 并行召回、检索证据首 delta 与结构化方案 10 秒规则兜底 |
| v1.3 | 2026-12-07 | T75 增加只读展示角色 `OBSERVER` 的后端/AI 写操作拦截约定，并移除大屏 5 分钟自动刷新 |
| v1.4 | 2026-12-07 | T76 增加大屏统计基准日 `smartquote.dashboard.anchor-date`（默认 2026-12-07），前端大屏 `STATS_TODAY` 与服务端保持一致 |
| v1.5 | 2026-12-07 | T77 增加 2C2G 轻量部署：文件存储抽象（MinIO/本地磁盘）、审批提醒本地定时扫描、`docker-compose.lite.yml` 6 容器方案 |
