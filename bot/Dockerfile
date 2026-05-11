ARG CI_IMAGE=maven:3.9.12-eclipse-temurin-25-noble
ARG RUNTIME_IMAGE=eclipse-temurin:25-jre-noble

# ========== 1. Образ для сборки (полный Maven + JDK) ==========
FROM $CI_IMAGE AS builder
ARG SRC_DIR=.
WORKDIR /build

# Шаг 1: копируем ТОЛЬКО pom.xml файлы всех модулей - это позволит кэшировать зависимости
COPY $SRC_DIR/pom.xml .
COPY $SRC_DIR/scrapper/pom.xml scrapper/
COPY $SRC_DIR/bot/pom.xml bot/
COPY $SRC_DIR/ai-agent/pom.xml ai-agent/
COPY $SRC_DIR/e2e-tests/pom.xml e2e-tests/
COPY $SRC_DIR/build-report-aggregate/pom.xml build-report-aggregate/

# Шаг 2: скачиваем зависимости (этот слой кэшируется пока pom.xml не меняется)
RUN mvn dependency:go-offline -pl bot -am -B

# Шаг 3: копируем исходный код нужного модуля
COPY $SRC_DIR/bot/src bot/src

# Шаг 4: собираем только модуль bot + его зависимости
RUN mvn -pl bot -am clean package -DskipTests -B

# Извлекаем слои для оптимального layering
RUN java -Djarmode=tools -jar bot/target/bot-*.jar extract \
    --layers --launcher --destination bot/target/extracted

# ========== 2. Runtime образ (только JRE, без Maven, без исходников) ==========
FROM $RUNTIME_IMAGE AS runner
WORKDIR /app

# Устанавливаем curl для healthcheck в docker-compose
USER root
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
# UID 1000 - стандартный непривилегированный пользователь
USER 1000:1000

ARG BUILDER_APP_DIR=/build

# Копируем слои в правильном порядке (наименее изменяемые первыми - лучше кэшируется)
COPY --from=builder $BUILDER_APP_DIR/bot/target/extracted/dependencies/ ./
COPY --from=builder $BUILDER_APP_DIR/bot/target/extracted/spring-boot-loader/ ./
COPY --from=builder $BUILDER_APP_DIR/bot/target/extracted/snapshot-dependencies/ ./
COPY --from=builder $BUILDER_APP_DIR/bot/target/extracted/application/ ./

# Документируем порт (реальный проброс в docker-compose)
EXPOSE 8080

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
