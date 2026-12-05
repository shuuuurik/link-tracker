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
RUN mvn dependency:go-offline -pl scrapper -am -B

# Шаг 3: копируем исходный код нужного модуля
COPY $SRC_DIR/scrapper/src scrapper/src

# Шаг 4: собираем только модуль scrapper + его зависимости
RUN mvn -pl scrapper -am clean package -DskipTests -B

# Извлекаем слои для оптимального layering
RUN java -Djarmode=tools -jar scrapper/target/scrapper-*.jar extract \
    --layers --launcher --destination scrapper/target/extracted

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
COPY --from=builder $BUILDER_APP_DIR/scrapper/target/extracted/dependencies/ ./
COPY --from=builder $BUILDER_APP_DIR/scrapper/target/extracted/spring-boot-loader/ ./
COPY --from=builder $BUILDER_APP_DIR/scrapper/target/extracted/snapshot-dependencies/ ./
COPY --from=builder $BUILDER_APP_DIR/scrapper/target/extracted/application/ ./

# Документируем порт (реальный проброс в docker-compose)
EXPOSE 8081

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
