# ==============================================
# 隐患排查系统 - 管理后台前端 Dockerfile
# 基于多阶段构建，支持 ARM64 和 AMD64 架构
# ==============================================

# ==================== 构建阶段 ====================
FROM node:18-slim AS builder

# 设置工作目录
WORKDIR /build

# 复制 package.json 先安装依赖（利用 Docker 缓存）
COPY package*.json ./
RUN npm install --registry=https://registry.npmmirror.com

# 复制源代码并构建
COPY . .
RUN npm run build

# ==================== 运行阶段 ====================
# 使用官方 nginx 镜像（基于 Debian，支持 ARM64 和 AMD64）
FROM nginx:1.25

# 镜像元信息
LABEL maintainer="hazard-inspection"
LABEL description="隐患排查系统管理后台前端"
LABEL version="1.0.0"

# 设置时区
ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# 删除默认配置和页面
RUN rm -rf /usr/share/nginx/html/* && rm /etc/nginx/conf.d/default.conf

# 复制自定义 nginx 配置
COPY nginx.conf /etc/nginx/conf.d/default.conf

# 从构建阶段复制构建产物
COPY --from=builder /build/dist /usr/share/nginx/html

# 暴露端口
EXPOSE 80

# 健康检查
HEALTHCHECK --interval=30s --timeout=10s --retries=3 \
    CMD curl -f http://localhost/ || exit 1

# 启动 nginx
CMD ["nginx", "-g", "daemon off;"]
