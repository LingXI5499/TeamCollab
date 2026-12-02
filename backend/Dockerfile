# 后端镜像：Maven 构建 + JRE 运行
# 说明：构建上下文是 backend/，多模块按 reactor 一起打包，只有 service 模块出可执行 jar。
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY . .
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build --chown=app:app /workspace/teamcollab-service/target/teamcollab-service-0.0.1-SNAPSHOT.jar /app/app.jar
USER app
EXPOSE 8080
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m -Dfile.encoding=UTF-8"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
