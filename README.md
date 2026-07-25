# 隐患排查微信小程序

适用于石油、医药化工行业的隐患排查管理系统，包含微信小程序端、Web管理后台和后端服务。

---

## How to Run

### 🚀 方式一：Docker 一键启动（推荐，最简单）

> 适合不懂技术的用户，只需要安装 Docker 即可

#### 第一步：安装 Docker Desktop

1. 访问 Docker 官网下载页面：https://www.docker.com/products/docker-desktop/
2. 根据您的电脑系统选择对应版本下载：
   - Windows 用户：下载 "Docker Desktop for Windows"
   - Mac 用户：下载 "Docker Desktop for Mac"
3. 双击下载的安装包，按照提示完成安装
4. 安装完成后，启动 Docker Desktop
5. 等待 Docker 图标变为绿色（表示已启动）

#### 第二步：下载项目代码

**方法A：直接下载（推荐新手）**
1. 在项目页面点击绿色的 "Code" 按钮
2. 选择 "Download ZIP"
3. 解压下载的压缩包到任意位置（如：D:\projects\hazard）

**方法B：使用 Git 命令**
```bash
git clone <仓库地址>
cd hazard-inspection
```

#### 第三步：启动系统

1. **Windows 用户**：
   - 双击项目根目录下的 `start.bat` 文件
   - 或者按住 Shift 键，在项目文件夹空白处右键，选择"在此处打开 PowerShell"
   - 输入命令：`docker-compose up --build -d`

2. **Mac/Linux 用户**：
   - 打开终端，进入项目目录
   - 输入命令：`docker-compose up --build -d`

3. 等待下载和启动（首次启动约需 5-10 分钟）

4. 看到类似以下信息表示启动成功：
   ```
   Creating hazard-mysql ... done
   Creating hazard-backend ... done
   Creating hazard-frontend-admin ... done
   ```

#### 第四步：访问系统

| 服务 | 地址 | 说明 |
|------|------|------|
| 管理后台 | http://localhost:8081 | 浏览器打开此地址 |
| 后端接口 | http://localhost:8080 | 小程序连接此地址 |

#### 常用命令速查

```bash
# 启动所有服务
docker-compose up -d

# 停止所有服务
docker-compose down

# 查看运行状态
docker-compose ps

# 查看日志（排查问题时使用）
docker-compose logs -f

# 重新构建并启动（代码修改后使用）
docker-compose up --build -d

# 清理所有数据重新开始
docker-compose down -v
docker-compose up --build -d
```

#### 常见问题解答

**Q: 启动时报错 "port is already allocated"**
A: 端口被占用，请关闭占用端口的程序，或修改 docker-compose.yml 中的端口号

**Q: 启动时报错 "Cannot connect to the Docker daemon"**
A: Docker Desktop 未启动，请先启动 Docker Desktop

**Q: 数据库连接失败**
A: 等待 MySQL 容器完全启动（约30秒），然后重启后端服务：
```bash
docker-compose restart backend
```

---

### 🔧 方式二：本地开发环境启动（适合开发者）

#### 环境要求

| 软件 | 版本要求 | 下载地址 |
|------|----------|----------|
| JDK | 17 或更高 | https://adoptium.net/ |
| Maven | 3.6+ | https://maven.apache.org/download.cgi |
| Node.js | 18+ | https://nodejs.org/ |
| MySQL | 8.0+ | https://dev.mysql.com/downloads/ |

#### 1. 配置数据库

```bash
# 登录 MySQL
mysql -u root -p

# 创建数据库
CREATE DATABASE hazard_inspection DEFAULT CHARACTER SET utf8mb4;

# 退出 MySQL
exit

# 导入数据表
mysql -u root -p hazard_inspection < sql/schema.sql
```

#### 2. 启动后端服务

```bash
cd backend

# 修改数据库配置（重要！）
# 编辑 src/main/resources/application.yml
# 修改 spring.datasource.password 为您的 MySQL 密码

# 安装依赖并启动
mvn spring-boot:run
```

启动成功标志：看到 `Started HazardApplication in X seconds`

#### 3. 启动管理后台前端

```bash
cd frontend-admin

# 安装依赖
npm install

# 启动开发服务器
npm run dev
```

启动成功后访问：http://localhost:3000

#### 4. 配置微信小程序

1. 下载并安装 [微信开发者工具](https://developers.weixin.qq.com/miniprogram/dev/devtools/download.html)
2. 打开微信开发者工具，选择"导入项目"
3. 项目目录选择 `frontend-mp` 文件夹
4. AppID 可以先使用测试号（点击"使用测试号"）
5. **勾选「不校验合法域名」**：详情 → 本地设置 → 勾选「不校验合法域名、web-view（业务域名）、TLS版本以及HTTPS证书」
6. 修改 `app.js` 中的 `baseUrl`：
   - 本地开发：`http://localhost:8080/api/wx`
   - Docker部署：`http://你的服务器IP:8080/api/wx`
   

## Services

### 服务端口说明

| 服务 | 端口 | 技术栈 | 说明 |
|------|------|--------|------|
| MySQL | 3306 | MySQL 8.0 | 数据库服务 |
| Backend | 8080 | Spring Boot 3 | 后端 API 服务 |
| Frontend-Admin | 8081 | Vue3 + Nginx | 管理后台前端 |
| Frontend-MP | - | 原生小程序 | 微信开发者工具运行 |

### Docker 容器说明

| 容器名 | 镜像 | 架构支持 | 健康检查 |
|--------|------|----------|----------|
| hazard-mysql | mysql:8.0 | AMD64, ARM64 | ✅ |
| hazard-backend | eclipse-temurin:17 | AMD64, ARM64 | ✅ |
| hazard-frontend-admin | nginx:1.25 | AMD64, ARM64 | ✅ |

### API 接口文档

#### 小程序端接口 (`/api/wx/`)

| 接口 | 方法 | 说明 |
|------|------|------|
| `/auth/login` | POST | 微信登录 |
| `/hazard/submit` | POST | 提交隐患 |
| `/hazard/list` | GET | 获取隐患列表 |
| `/hazard/{id}` | GET | 获取隐患详情 |
| `/hazard/{id}/push` | POST | 推送到下一级 |
| `/hazard/{id}/assign` | POST | 指派整改人 |
| `/hazard/{id}/rectify` | POST | 提交整改 |
| `/hazard/{id}/review` | POST | 复查 |
| `/hazard/{id}/accept` | POST | 验收 |
| `/ai/analyze` | POST | AI分析图片 |
| `/regulation/list` | GET | 获取法规列表 |

#### 管理后台接口 (`/api/admin/`)

| 接口 | 方法 | 说明 |
|------|------|------|
| `/auth/login` | POST | 管理员登录 |
| `/user/list` | GET | 用户列表 |
| `/user/{id}` | PUT | 更新用户 |
| `/hazard/list` | GET | 隐患列表 |
| `/hazard/export` | GET | 导出Excel |
| `/hazard/statistics` | GET | 统计数据 |
| `/regulation/*` | CRUD | 法规管理 |
| `/log/list` | GET | 操作日志 |

---

## 测试账号

### Web 管理后台

| 项目 | 内容 |
|------|------|
| 访问地址 | http://localhost:8081 |
| 用户名 | admin |
| 密码 | admin123 |

### 微信小程序

> **Mock 模式说明**：系统默认开启 Mock 模式，无需真实微信 AppID 即可测试登录。
> 
> Mock 模式下，直接点击"登录"按钮即可自动创建测试用户，方便本地开发和演示。

- **Mock 模式（默认开启）**：点击登录按钮即可自动注册为 **1级用户**
- **真实模式**：配置微信 AppID/AppSecret 后，使用微信扫码登录
- 管理员可在后台调整用户层级（1-5级）

#### 关闭 Mock 模式（生产环境）

在 `docker-compose.yml` 中添加环境变量：

```yaml
environment:
  WECHAT_MOCK_ENABLED: false
  WECHAT_APPID: your_real_appid
  WECHAT_APPSECRET: your_real_secret
```

### 用户层级说明

| 层级 | 角色 | 权限 |
|------|------|------|
| 1级 | 一线员工 | 上报隐患、推送到2级 |
| 2级 | 班组长 | 接收隐患、推送到3级、指派整改 |
| 3级 | 车间主任 | 接收隐患、推送到4级、指派整改 |
| 4级 | 安全主管 | 接收隐患、推送到5级、复查 |
| 5级 | 厂长/经理 | 接收隐患、最终验收 |

---

## 题目内容

### 原始需求

制作一款适用于石油、医药化工的隐患排查微信小程序，具体要求：

1. **图片上传+AI分析**
   - 上传现场照片
   - AI自动识别安全隐患
   - 展示违反的法规条款
   - 用户可选择/确认违规项

2. **五级推送机制**
   - 1级用户 → 2级用户
   - 2级用户 → 3级用户
   - 依次类推，共5级

3. **隐患状态流转**
   - 待处理 → 已推送 → 整改中 → 待复查 → 待验收 → 已闭环

4. **订阅消息通知**
   - 隐患推送时发送微信通知
   - 需用户授权订阅

5. **数据导出**
   - 支持Excel格式导出
   - 包含完整隐患信息

### AI 接口配置

| 配置项 | 值 |
|--------|-----|
| 接口地址 | https://www.dmxapi.cn/ |
| API Key | sk-j1R7Dz9J5lLR9eNLG8zQ53Nae19zk6LOMGwZZyAq8lupV5A7 |
| 模型 | gemini-3-pro-preview |

---

## 项目结构

```
hazard-inspection/
├── 📁 docs/                       # 设计文档
│   └── project_design.md          # 系统设计文档
├── 📁 sql/                        # 数据库脚本
│   └── schema.sql                 # 建表语句
├── 📁 backend/                    # 后端项目 (Spring Boot)
│   ├── Dockerfile                 # Docker构建文件
│   ├── pom.xml                    # Maven依赖
│   └── src/
│       └── main/
│           ├── java/com/hazard/
│           │   ├── common/        # 公共类(结果封装、异常、常量)
│           │   ├── config/        # 配置类(全局异常、跨域、MyBatis)
│           │   ├── controller/    # 控制器(接口入口)
│           │   ├── service/       # 服务层(业务逻辑)
│           │   ├── mapper/        # 数据访问层
│           │   ├── entity/        # 实体类
│           │   ├── dto/           # 数据传输对象
│           │   ├── vo/            # 视图对象
│           │   └── util/          # 工具类
│           └── resources/
│               ├── application.yml # 配置文件
│               └── mapper/        # MyBatis XML
├── 📁 frontend-admin/             # 管理后台 (Vue3)
│   ├── Dockerfile
│   ├── nginx.conf
│   ├── package.json
│   └── src/
│       ├── api/                   # API接口
│       ├── router/                # 路由配置
│       ├── store/                 # 状态管理
│       ├── styles/                # 全局样式
│       ├── utils/                 # 工具函数
│       └── views/                 # 页面组件
├── 📁 frontend-mp/                # 微信小程序
│   ├── app.json                   # 小程序配置
│   ├── app.js                     # 入口文件
│   ├── pages/                     # 页面
│   │   ├── index/                 # 首页
│   │   ├── report/                # 上报隐患
│   │   ├── list/                  # 隐患列表
│   │   ├── detail/                # 隐患详情
│   │   ├── rectify/               # 提交整改
│   │   └── mine/                  # 我的
│   └── utils/                     # 工具类
├── 📄 docker-compose.yml          # Docker编排
├── 📄 .gitignore                  # Git忽略
├── 📄 start.bat                   # Windows启动脚本
├── 📄 start.sh                    # Linux/Mac启动脚本
└── 📄 README.md                   # 说明文档
```

---

## 业务流程图

```
┌─────────────────────────────────────────────────────────────────┐
│                        隐患排查流程                              │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│   ┌─────────┐    ┌─────────┐    ┌─────────┐                    │
│   │ 拍照上传 │───▶│ AI分析  │───▶│ 选择法规 │                    │
│   └─────────┘    └─────────┘    └─────────┘                    │
│        │                              │                         │
│        ▼                              ▼                         │
│   ┌─────────┐                   ┌─────────┐                    │
│   │ 填写描述 │◀──────────────────│ 提交隐患 │                    │
│   └─────────┘                   └─────────┘                    │
│                                       │                         │
│                                       ▼                         │
│   ┌─────────────────────────────────────────────────────────┐  │
│   │                    五级推送流程                          │  │
│   │  1级 ──▶ 2级 ──▶ 3级 ──▶ 4级 ──▶ 5级                    │  │
│   │  员工    班组长   车间主任  安全主管  厂长               │  │
│   └─────────────────────────────────────────────────────────┘  │
│                                       │                         │
│                                       ▼                         │
│   ┌─────────┐    ┌─────────┐    ┌─────────┐    ┌─────────┐   │
│   │ 指派整改 │───▶│ 提交整改 │───▶│  复查   │───▶│  验收   │   │
│   └─────────┘    └─────────┘    └─────────┘    └─────────┘   │
│                                                      │         │
│                                                      ▼         │
│                                                 ┌─────────┐   │
│                                                 │  闭环   │   │
│                                                 └─────────┘   │
└─────────────────────────────────────────────────────────────────┘
```

---

## 配置说明

### 必须修改的配置

| 配置项 | 文件位置 | 说明 |
|--------|----------|------|
| 数据库密码 | `backend/src/main/resources/application.yml` 或环境变量 | 默认: 123456 (本地) / hazard123456 (Docker) |
| 小程序后端地址 | `frontend-mp/app.js` | 修改 baseUrl 为实际地址 |

### 可选配置（Mock 模式无需配置）

> 系统默认开启 **Mock 模式**，以下配置仅在生产环境需要：

| 配置项 | 文件位置 | 说明 |
|--------|----------|------|
| Mock 模式开关 | `backend/application.yml` | 默认: true（开启Mock）|
| 微信 AppID | `backend/application.yml` + `frontend-mp/project.config.json` | 真实的小程序 AppID |
| 微信 AppSecret | `backend/application.yml` | 在微信公众平台获取 |
| 订阅消息模板ID | `backend/application.yml` | 在微信公众平台申请 |

### 环境变量配置（Docker 方式）

在 `docker-compose.yml` 中可以通过环境变量覆盖默认配置：

```yaml
environment:
  # 数据库配置
  SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/hazard_inspection
  SPRING_DATASOURCE_USERNAME: root
  SPRING_DATASOURCE_PASSWORD: your_password
  
  # 微信配置（Mock模式无需配置）
  WECHAT_MOCK_ENABLED: true          # true=Mock模式, false=真实微信登录
  WECHAT_APPID: your_appid           # 真实AppID（Mock模式下可不填）
  WECHAT_APPSECRET: your_secret      # 真实AppSecret（Mock模式下可不填）
```

#### Mock 模式与真实模式对比

| 特性 | Mock 模式 (默认) | 真实模式 |
|------|-----------------|---------|
| 适用场景 | 本地开发、演示、测试 | 生产环境 |
| 微信配置 | 无需配置 | 需要真实 AppID/AppSecret |
| 登录方式 | 点击登录自动创建用户 | 微信扫码授权 |
| 订阅消息 | 不发送 | 发送真实微信通知 |

---

## 小程序发布指南

### 1. 注册小程序

1. 访问 [微信公众平台](https://mp.weixin.qq.com/)
2. 点击"立即注册" → 选择"小程序"
3. 按照提示完成企业认证

### 2. 获取 AppID 和 AppSecret

1. 登录微信公众平台
2. 左侧菜单选择"开发" → "开发管理"
3. 在"开发设置"中查看 AppID 和 AppSecret

### 3. 配置服务器域名

1. 在"开发管理" → "开发设置"中
2. 配置"服务器域名"：
   - request合法域名：`https://your-domain.com`
   - uploadFile合法域名：`https://your-domain.com`

### 4. 申请订阅消息模板

1. 左侧菜单选择"功能" → "订阅消息"
2. 点击"选用"
3. 选择"隐患通知"类模板
4. 记录模板ID，配置到后端

### 5. 提交审核

1. 在微信开发者工具中点击"上传"
2. 登录微信公众平台
3. 在"管理" → "版本管理"中提交审核
4. 等待审核通过后发布

---

## 技术支持

如遇到问题，请按以下步骤排查：

1. **检查日志**：`docker-compose logs -f`
2. **检查服务状态**：`docker-compose ps`
3. **重启服务**：`docker-compose restart`
4. **清理重建**：`docker-compose down -v && docker-compose up --build -d`

---

## License

MIT License
