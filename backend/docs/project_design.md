# 隐患排查微信小程序 - 系统设计文档

> 适用于石油、医药化工行业的隐患排查管理系统

## 一、系统架构

```mermaid
flowchart TD
    subgraph 客户端
        A[微信小程序] 
        B[Web管理后台]
    end
    
    subgraph 后端服务
        C[Spring Boot API Server]
        D[JWT认证]
        E[AI分析服务]
    end
    
    subgraph 数据层
        F[(MySQL数据库)]
        G[文件存储]
    end
    
    subgraph 第三方服务
        H[微信开放平台]
        I[AI接口-DMX API]
    end
    
    A --> C
    B --> C
    C --> D
    C --> E
    C --> F
    C --> G
    A --> H
    E --> I
    H --> C
```

## 二、ER图

```mermaid
erDiagram
    USER ||--o{ HAZARD : "上报"
    USER ||--o{ HAZARD_LOG : "操作"
    HAZARD ||--o{ HAZARD_LOG : "记录"
    HAZARD ||--o{ HAZARD_IMAGE : "包含"
    HAZARD ||--o{ HAZARD_REGULATION : "关联"
    REGULATION ||--o{ HAZARD_REGULATION : "被引用"
    
    USER {
        bigint id PK "用户ID"
        string openid "微信OpenID"
        string nickname "昵称"
        string avatar "头像"
        string phone "手机号"
        int level "用户层级1-5"
        int status "状态0禁用1启用"
        datetime create_time "创建时间"
    }
    
    ADMIN {
        bigint id PK "管理员ID"
        string username "用户名"
        string password "密码"
        string name "姓名"
        int status "状态"
        datetime create_time "创建时间"
    }
    
    HAZARD {
        bigint id PK "隐患ID"
        string hazard_no "隐患编号"
        bigint reporter_id FK "上报人ID"
        string description "隐患描述"
        string ai_analysis "AI分析结果"
        int status "状态"
        int current_level "当前处理层级"
        bigint assignee_id FK "当前处理人ID"
        string rectify_desc "整改说明"
        datetime rectify_time "整改时间"
        bigint rectify_user_id FK "整改人ID"
        bigint review_user_id FK "复查人ID"
        datetime review_time "复查时间"
        bigint accept_user_id FK "验收人ID"
        datetime accept_time "验收时间"
        datetime create_time "创建时间"
    }
    
    HAZARD_IMAGE {
        bigint id PK "图片ID"
        bigint hazard_id FK "隐患ID"
        string image_url "图片URL"
        int type "类型1上报2整改"
        datetime create_time "创建时间"
    }
    
    REGULATION {
        bigint id PK "法规ID"
        string code "法规编号"
        string title "法规标题"
        string content "法规内容"
        string category "分类"
        int status "状态"
        datetime create_time "创建时间"
    }
    
    HAZARD_REGULATION {
        bigint id PK "ID"
        bigint hazard_id FK "隐患ID"
        bigint regulation_id FK "法规ID"
    }
    
    HAZARD_LOG {
        bigint id PK "日志ID"
        bigint hazard_id FK "隐患ID"
        bigint user_id FK "操作人ID"
        string action "操作类型"
        string content "操作内容"
        string remark "备注"
        datetime create_time "操作时间"
    }
    
    OPERATION_LOG {
        bigint id PK "日志ID"
        bigint user_id FK "操作人ID"
        string user_type "用户类型"
        string module "模块"
        string action "操作"
        string content "内容"
        string ip "IP地址"
        datetime create_time "操作时间"
    }
```

## 三、接口清单

### 3.1 小程序端接口

#### 认证模块 (AuthController)
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/wx/login | 微信登录 |
| GET | /api/wx/user/info | 获取用户信息 |
| PUT | /api/wx/user/info | 更新用户信息 |

#### 隐患模块 (HazardController)
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/wx/hazard/upload-image | 上传图片 |
| POST | /api/wx/hazard/ai-analyze | AI分析图片 |
| POST | /api/wx/hazard/submit | 提交隐患 |
| GET | /api/wx/hazard/list | 获取隐患列表 |
| GET | /api/wx/hazard/detail/{id} | 获取隐患详情 |
| POST | /api/wx/hazard/push/{id} | 推送隐患 |
| POST | /api/wx/hazard/rectify/{id} | 提交整改 |
| POST | /api/wx/hazard/review/{id} | 复查 |
| POST | /api/wx/hazard/accept/{id} | 验收 |

#### 法规模块 (RegulationController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/wx/regulation/list | 获取法规列表 |
| GET | /api/wx/regulation/search | 搜索法规 |

### 3.2 Web管理后台接口

#### 管理员认证 (AdminAuthController)
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/admin/login | 管理员登录 |
| POST | /api/admin/logout | 退出登录 |
| GET | /api/admin/info | 获取管理员信息 |

#### 用户管理 (AdminUserController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/admin/user/list | 用户列表 |
| PUT | /api/admin/user/level/{id} | 设置用户层级 |
| PUT | /api/admin/user/status/{id} | 设置用户状态 |

#### 隐患管理 (AdminHazardController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/admin/hazard/list | 隐患列表 |
| GET | /api/admin/hazard/detail/{id} | 隐患详情 |
| GET | /api/admin/hazard/export | 导出Excel |
| GET | /api/admin/hazard/statistics | 统计数据 |

#### 法规管理 (AdminRegulationController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/admin/regulation/list | 法规列表 |
| POST | /api/admin/regulation | 新增法规 |
| PUT | /api/admin/regulation/{id} | 修改法规 |
| DELETE | /api/admin/regulation/{id} | 删除法规 |

#### 操作日志 (AdminLogController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/admin/log/list | 日志列表 |

## 四、状态流转

### 隐患状态定义
| 状态码 | 状态名 | 说明 |
|--------|--------|------|
| 0 | 待处理 | 刚上报，等待推送 |
| 1 | 已推送 | 已推送至下一级 |
| 2 | 整改中 | 已指派整改人 |
| 3 | 待复查 | 整改完成，等待复查 |
| 4 | 待验收 | 复查通过，等待验收 |
| 5 | 已闭环 | 验收通过，流程结束 |
| 6 | 已驳回 | 复查/验收不通过 |

### 状态流转图
```mermaid
stateDiagram-v2
    [*] --> 待处理: 上报隐患
    待处理 --> 已推送: 推送
    已推送 --> 已推送: 继续推送(未到5级)
    已推送 --> 整改中: 指派整改人
    整改中 --> 待复查: 提交整改
    待复查 --> 待验收: 复查通过
    待复查 --> 已驳回: 复查不通过
    已驳回 --> 整改中: 重新整改
    待验收 --> 已闭环: 验收通过
    待验收 --> 已驳回: 验收不通过
    已闭环 --> [*]
```

## 五、UI/UX 规范

### 5.1 色彩规范
| 用途 | 色值 | 说明 |
|------|------|------|
| 主色调 | #1890FF | 品牌蓝，用于主要按钮、链接 |
| 成功色 | #52C41A | 成功状态、完成状态 |
| 警告色 | #FAAD14 | 警告提示、待处理状态 |
| 危险色 | #FF4D4F | 错误提示、删除操作 |
| 文字主色 | #333333 | 主要文字 |
| 文字次色 | #666666 | 次要文字 |
| 文字辅助 | #999999 | 辅助文字、占位符 |
| 背景色 | #F5F7FA | 页面背景 |
| 卡片背景 | #FFFFFF | 卡片背景 |
| 边框色 | #E8E8E8 | 边框、分割线 |

### 5.2 间距规范
| 名称 | 值 | 用途 |
|------|------|------|
| xs | 4px | 紧凑间距 |
| sm | 8px | 小间距 |
| md | 16px | 常规间距 |
| lg | 24px | 大间距 |
| xl | 32px | 超大间距 |

### 5.3 圆角规范
| 名称 | 值 | 用途 |
|------|------|------|
| 小圆角 | 4px | 小按钮、标签 |
| 中圆角 | 8px | 卡片、输入框 |
| 大圆角 | 16px | 弹窗、大卡片 |

### 5.4 字体规范
| 用途 | 字号 | 字重 |
|------|------|------|
| 大标题 | 20px | 600 |
| 标题 | 16px | 500 |
| 正文 | 14px | 400 |
| 辅助文字 | 12px | 400 |

## 六、目录结构

```
hazard-inspection/
├── docs/                          # 文档目录
│   └── project_design.md          # 设计文档
├── sql/                           # SQL脚本
│   └── schema.sql                 # 建表语句
├── backend/                       # 后端项目
│   ├── pom.xml
│   └── src/main/java/com/hazard/
│       ├── HazardApplication.java # 启动类
│       ├── config/                # 配置类
│       ├── controller/            # 控制器
│       ├── service/               # 服务层
│       ├── mapper/                # 数据访问层
│       ├── entity/                # 实体类
│       ├── dto/                   # 数据传输对象
│       ├── vo/                    # 视图对象
│       ├── common/                # 公共类
│       └── util/                  # 工具类
├── admin/                         # Web管理后台
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── api/                   # API接口
│       ├── store/                 # 状态管理
│       ├── views/                 # 页面
│       ├── components/            # 组件
│       └── utils/                 # 工具
├── miniprogram/                   # 微信小程序
│   ├── app.js
│   ├── app.json
│   ├── app.wxss
│   ├── pages/                     # 页面
│   ├── components/                # 组件
│   └── utils/                     # 工具
└── README.md                      # 启动说明
```
