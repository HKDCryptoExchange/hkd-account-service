# ============================================================
# HKD Account Service Dockerfile
# 多阶段构建，优化镜像大小
# ============================================================

# ============================================================
# 阶段1：构建阶段（使用Maven镜像）
# ============================================================
FROM maven:3.9-eclipse-temurin-21-alpine AS builder

WORKDIR /build

# 复制pom文件（利用Docker缓存）
COPY pom.xml .
COPY hkd-account-api/pom.xml hkd-account-api/
COPY hkd-account-dao/pom.xml hkd-account-dao/
COPY hkd-account-service/pom.xml hkd-account-service/

# 下载依赖（利用Docker缓存层）
RUN mvn dependency:go-offline -B

# 复制源代码
COPY hkd-account-api/src hkd-account-api/src
COPY hkd-account-dao/src hkd-account-dao/src
COPY hkd-account-service/src hkd-account-service/src

# 构建项目（跳过测试，减少构建时间）
RUN mvn clean package -DskipTests -B

# ============================================================
# 阶段2：运行阶段（使用JRE镜像）
# ============================================================
FROM eclipse-temurin:21-jre-alpine

# 设置工作目录
WORKDIR /app

# 创建非root用户
RUN addgroup -g 1000 hkd && \
    adduser -D -u 1000 -G hkd hkd

# 从构建阶段复制jar文件
COPY --from=builder /build/hkd-account-service/target/*.jar app.jar

# 修改文件所有者
RUN chown -R hkd:hkd /app

# 切换到非root用户
USER hkd

# 暴露端口
EXPOSE 8002

# 健康检查
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://localhost:8002/actuator/health || exit 1

# JVM参数优化
ENV JAVA_OPTS="-Xms512m -Xmx1024m \
    -XX:+UseG1GC \
    -XX:MaxGCPauseMillis=200 \
    -XX:+HeapDumpOnOutOfMemoryError \
    -XX:HeapDumpPath=/app/logs/heapdump.hprof \
    -Djava.security.egd=file:/dev/./urandom"

# 启动命令
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
