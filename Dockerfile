# syntax=docker/dockerfile:1
# 若云端构建连 docker/dockerfile:1 前端镜像都拉不下来（429），可把上一行改为：
# # syntax=docker.m.daocloud.io/docker/dockerfile:1
#
# 海员培训平台 —— 管理后台 + Spring Boot 单镜像
#
# 构建要求：Docker BuildKit，建议在 amd64 构建机执行；
# Apple Silicon 本机构建完整镜像请加 --platform linux/amd64（会走模拟，较慢）。
#
# 前端使用「预构建产物」：本镜像不再执行 pnpm build，而是直接 COPY
# yudao-ui/yudao-ui-admin-vue3/dist-prod/（该目录已提交到 Git）。
# 改完前端后必须先在本机执行并提交产物，再触发云端构建：
#   cd yudao-ui/yudao-ui-admin-vue3 && pnpm build:prod
#   git add dist-prod && git commit
#
# 更快的本机构建方式见 deploy/runtime/Dockerfile + deploy/prepare-runtime.sh。
#
# 依赖缓存：下面的 RUN --mount=type=cache 需要 BuildKit（Docker 23+ 默认开启）。
# 若微信云托管构建日志报 "unknown flag: --mount"，说明其构建器不支持 BuildKit，
# 删掉对应行的 --mount=type=cache 参数即可，其余不受影响。
#
# 基础镜像源：默认走 DaoCloud 镜像站，避免云端构建机直连 Docker Hub 被限流（429），
# 也绕过腾讯云内部镜像站证书过期的问题。
# 已用 deploy/sync-base-images.sh 同步到自有 CCR 时，用 --build-arg 覆盖：
#   --build-arg MAVEN_IMAGE=ccr.ccs.tencentyun.com/<ns>/maven:3.9-eclipse-temurin-25
#   --build-arg JRE_IMAGE=ccr.ccs.tencentyun.com/<ns>/eclipse-temurin:25-jre-alpine
ARG MAVEN_IMAGE=docker.m.daocloud.io/library/maven:3.9-eclipse-temurin-25
ARG JRE_IMAGE=docker.m.daocloud.io/library/eclipse-temurin:25-jre-alpine

##############################
# 1. 构建后端
##############################
FROM ${MAVEN_IMAGE} AS server-builder
WORKDIR /build

ENV MAVEN_OPTS="-Xmx2g"
COPY .mvn/ .mvn/
COPY lombok.config ./
COPY pom.xml ./
COPY yudao-dependencies/ yudao-dependencies/
COPY yudao-framework/ yudao-framework/
COPY yudao-server/ yudao-server/
COPY yudao-module-system/ yudao-module-system/
COPY yudao-module-infra/ yudao-module-infra/
COPY yudao-module-member/ yudao-module-member/
COPY yudao-module-mp/ yudao-module-mp/
COPY yudao-module-pay/ yudao-module-pay/
COPY yudao-module-maritime/ yudao-module-maritime/
COPY deploy/settings.xml /build/settings.xml

# -pl yudao-server -am：只构建 server 及其依赖模块
# 产物：/build/yudao-server/target/yudao-server.jar
# 缓存 /root/.m2：依赖下载是首次构建最慢的部分，缓存后重建只需要编译
RUN --mount=type=cache,target=/root/.m2 \
    mvn -s /build/settings.xml -T 4 -Dmaven.test.skip=true clean package -pl yudao-server -am

##############################
# 2. 运行时：nginx + JRE 25
##############################
FROM ${JRE_IMAGE} AS runtime

# nginx 用于托管前端静态文件 + 反向代理后端；curl 用于容器健康检查
# 国内 apk 源，避免 Alpine 官方 CDN 在构建时过慢
RUN sed -i 's|dl-cdn.alpinelinux.org|mirrors.aliyun.com|g' /etc/apk/repositories \
 && apk add --no-cache nginx tzdata curl ca-certificates \
 && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
 && echo "Asia/Shanghai" > /etc/timezone \
 && mkdir -p /run/nginx /app
WORKDIR /app

# 前端直接使用仓库中已提交的预构建产物（构建前先在本机 pnpm build:prod）
COPY yudao-ui/yudao-ui-admin-vue3/dist-prod/ /usr/share/nginx/html/
COPY --from=server-builder /build/yudao-server/target/yudao-server.jar /app/app.jar
COPY deploy/nginx.conf /etc/nginx/http.d/default.conf
COPY deploy/entrypoint.sh /app/entrypoint.sh
RUN chmod +x /app/entrypoint.sh

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow"

# 微信云托管「服务设置 - 端口」必须填 80
EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --start-period=120s --retries=3 \
  CMD curl -fsS http://127.0.0.1:48080/actuator/health || exit 1

ENTRYPOINT ["/app/entrypoint.sh"]
