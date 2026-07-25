# 隐患排查系统部署指南

## 1. 环境要求

- JDK 17+
- MySQL 8.0+
- Node.js 16+ (前端构建)
- 微信开发者工具 (小程序开发)

## 2. 数据库初始化

```bash
# 1. 创建数据库
mysql -u root -p < sql/schema.sql

# 2. 初始化法规和测试用户
mysql -u root -p hazard_inspection < sql/init_all.sql
```

## 3. 后端配置

### 3.1 环境变量配置

生产环境建议通过环境变量配置敏感信息：

```bash
# 数据库配置
export SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/hazard_inspection?useUnicode=true&characterEncoding=utf-8&useSSL=false&serverTimezone=Asia/Shanghai
export SPRING_DATASOURCE_USERNAME=your_username
export SPRING_DATASOURCE_PASSWORD=your_password

# JWT配置
export JWT_SECRET=your_jwt_secret_key_at_least_32_characters

# 微信小程序配置
export WECHAT_APPID=your_wechat_appid
export WECHAT_APPSECRET=your_wechat_appsecret
export WECHAT_MOCK_ENABLED=false  # 生产环境关闭Mock

# AI服务配置
export AI_BASE_URL=https://api.openai.com/v1
export AI_API_KEY=your_ai_api_key
export AI_MODEL=gpt-4-vision-preview

# 文件上传配置
export FILE_UPLOAD_PATH=/data/uploads
export FILE_BASE_URL=https://your-domain.com
```

### 3.2 文件上传路径配置

确保上传目录存在且有写入权限：

```bash
mkdir -p /data/uploads
chmod 755 /data/uploads
```

### 3.3 AI服务配置说明

支持的AI服务：
- OpenAI GPT-4 Vision
- 其他兼容OpenAI API格式的服务

配置示例：
```yaml
ai:
  base-url: https://api.openai.com/v1  # 或其他兼容API
  api-key: sk-xxx
  model: gpt-4-vision-preview
```

## 4. 测试用户说明

系统预置了5个层级的测试用户，用于功能测试：

| 层级 | 角色 | OpenID | 姓名 |
|------|------|--------|------|
| 1级 | 一线员工 | test_level1_001 | 张伟 |
| 1级 | 一线员工 | test_level1_002 | 李娜 |
| 1级 | 一线员工 | test_level1_003 | 王磊 |
| 2级 | 班组长 | test_level2_001 | 刘强 |
| 2级 | 班组长 | test_level2_002 | 陈芳 |
| 2级 | 班组长 | test_level2_003 | 杨军 |
| 3级 | 车间主任 | test_level3_001 | 赵明 |
| 3级 | 车间主任 | test_level3_002 | 孙静 |
| 4级 | 安全主管 | test_level4_001 | 周勇 |
| 4级 | 安全主管 | test_level4_002 | 吴敏 |
| 5级 | 厂长/经理 | test_level5_001 | 郑总 |
| 5级 | 厂长/经理 | test_level5_002 | 钱总 |

### Mock模式测试

开启Mock模式后（默认开启），微信登录会返回模拟用户：
- 首次登录自动创建1级用户
- 可在数据库中修改用户层级进行测试

## 5. 隐患处理流程

```
待处理(0) → 已推送(1) → 整改中(2) → 待复查(3) → 待验收(4) → 已闭环(5)
```

### 权限说明

| 操作 | 权限要求 |
|------|----------|
| 上报隐患 | 所有用户 |
| 推送隐患 | 上报人或当前层级用户，且未达最高层级 |
| 指派整改人 | 用户层级 >= 隐患当前层级 |
| 提交整改 | 被指派的整改人 |
| 复查 | 用户层级 >= 隐患当前层级 |
| 验收 | 用户层级 >= 4级 |

## 6. 常见问题

### Q: 小程序登录失败
A: 检查以下配置：
1. 微信AppID和AppSecret是否正确
2. Mock模式是否开启（开发环境建议开启）
3. 后端服务是否正常运行

### Q: AI分析无结果
A: 检查以下配置：
1. AI API Key是否配置
2. AI服务地址是否可访问
3. 查看后端日志获取详细错误信息

### Q: 文件上传失败
A: 检查以下配置：
1. 上传目录是否存在且有写入权限
2. 文件大小是否超过限制（默认10MB）
3. 小程序域名白名单是否配置

## 7. Docker部署

```bash
# 构建并启动
docker-compose up -d

# 查看日志
docker-compose logs -f backend
```

环境变量通过docker-compose.yml配置。
