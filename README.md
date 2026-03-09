# LinkTracker

LinkTracker – Telegram-бот, который отслеживает изменения на веб-страницах и оперативно информирует пользователя о них.

Это шаблон проекта, который вам необходимо взять за основу для разработки своей системы.
В данном файле должна находиться инструкция для ассистента по запуску и настройке бота.

Полезную для разработки проекта информацию вы можете найти в файле [HELP.md](./HELP.md).

## Запуск бота

В корне проекта создать файл `.env` и поместить в него:

```
TELEGRAM_BOT_TOKEN=<ваш токен бота>
GITHUB_TOKEN=<ваш токен>
STACKOVERFLOW_KEY=<ваш ключ>
STACKOVERFLOW_ACCESS_KEY=<ваш ключ>
```

## Запуск E2E тестов

```bash
mvn package -DskipTests
docker build -t link-tracker/bot:test ./bot
docker build -t link-tracker/scrapper:test ./scrapper
mvn verify -De2e.enabled=true
```

