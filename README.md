# LinkTracker

LinkTracker – Telegram-бот, который отслеживает изменения на веб-страницах и оперативно информирует пользователя о них.

Это шаблон проекта, который вам необходимо взять за основу для разработки своей системы.
В данном файле должна находиться инструкция для ассистента по запуску и настройке бота.

Полезную для разработки проекта информацию вы можете найти в файле [HELP.md](./HELP.md).

## Быстрый старт

### Создать файл переменных окружения `.env` в корне проекта

В созданный `.env` поместить содержимое `.env.example`, задав значения обязательным переменным:

```properties
TELEGRAM_BOT_TOKEN=<ваш токен бота>
GITHUB_TOKEN=<ваш токен>
STACKOVERFLOW_KEY=<ваш ключ>
STACKOVERFLOW_ACCESS_KEY=<ваш ключ>
```

### Запуск сервисов через Docker Compose

Сборка образов и запуск всех сервисов (PostgreSQL, Liquibase-миграции, Scrapper, Bot)

```shell
docker compose up --build
```

Со значениями переменных окружения по умолчанию Bot доступен на `http://localhost:8080`, Scrapper - на `http://localhost:8081`

Запуск в фоне (detached mode)

```shell
docker compose up --build -d
```

Остановка (данные PostgreSQL сохраняются в volume)

```shell
docker compose down
```

Полный сброс: остановка + удаление volume с данными БД

```shell
docker compose down -v
```

### Запуск без Docker (только из IDE / терминала)

Сборка всего проекта (компиляция + тесты)

```shell
mvn clean verify
```

Запуск только компиляции основных классов:

```shell
mvn compile
```

Запуск тестов:

```shell
mvn test
```

Для автоматического форматирования кода используйте команду:

```shell
mvn spotless:apply
```

Запуск линтеров:

```shell
mvn clean compile -am spotless:check modernizer:modernizer spotbugs:check pmd:check pmd:cpd-check
```

### Запуск E2E тестов

Сборка Docker-образов (контекст - корень проекта):

```shell
docker build -t link-tracker/bot -f bot/Dockerfile .
docker build -t link-tracker/scrapper -f scrapper/Dockerfile .
```

Запуск E2E тестов:

```shell
mvn verify -De2e.enabled=true
```

### Выбор реализации доступа к БД

В `scrapper/src/main/resources/application.yaml` или через переменную окружения:

```yaml
app:
  access-type: SQL   # raw SQL через JdbcClient (default)
  # access-type: ORM # Spring Data JPA / Hibernate
```

Обе реализации проходят один и тот же набор тестов.

### Интеграционные тесты Scrapper -> Kafka -> Bot

Для проверки полного пути сообщения от Scrapper через Kafka до Bot запустите:

```shell
mvn test -pl bot -am -Dtest=ScrapperKafkaBotIntegrationTest
```

Тест поднимает Kafka через Testcontainers (`apache/kafka-native:4.1.1`), симулирует отправку уведомления от Scrapper и проверяет что Bot вызвал `TelegramUpdateHandler.sendLinkUpdate` с корректными данными.

Для запуска всех тестов, связанных с Kafka интеграцией:

```shell
# Все Kafka-тесты в модуле Bot (consumer + интеграционный):
mvn test -pl bot -am -Dtest=LinkUpdateConsumerTest,ScrapperKafkaBotIntegrationTest

# Все Kafka-тесты в модуле Scrapper (KafkaNotificationSender + выбор механизма отправки нотификаций):
mvn test -pl scrapper -am -Dtest=KafkaNotificationSenderTest,KafkaNotificationSenderIntegrationTest,NotificationSenderSelectionTest
```

## Структура проекта

```
├── bot/                    # Telegram-бот
├── scrapper/               # Сервис мониторинга ссылок
│   └── src/main/resources/
│       └── db/changelog/   # Liquibase миграции (для Spring Boot тестов с Testcontainers)
├── migrations/             # Liquibase миграции (для внешнего запуска через Docker)
├── e2e-tests/              # End-to-end тесты с Testcontainers
└── docker-compose.yml      # Docker Compose для локального запуска
```

