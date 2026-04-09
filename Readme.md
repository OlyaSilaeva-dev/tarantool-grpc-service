# Tarantool gRPC Service

gRPC сервис для работы с Tarantool (ключ-значение хранилище).

## Быстрый старт

### Требования

- Docker Desktop (для запуска Tarantool)
- Java 8 или выше
- Maven

# 1. Запустить контейнер Tarantool
docker run -d --name tarantool -p 127.0.0.1:3301:3301 tarantool/tarantool:2.11

# 2. Проверить, что контейнер запущен
docker ps

# 3. Посмотреть логи (должна быть строка "bound to primary port 3301")
docker logs tarantool

# 4. Собрать проект
mvn clean package

# 5. Запустить gRPC сервер
mvn exec:java -Dexec.mainClass="com.vk.testtask.Main"

### Использование

После запуска сервера вы увидите приглашение `>`

**Доступные команды:**

| Команда | Описание | Пример |
|---------|----------|--------|
| `put <key> <value>` | Сохранить значение | `put name Alice` |
| `get <key>` | Получить значение | `get name` |
| `del <key>` | Удалить ключ | `del name` |
| `range <from> <to>` | Получить диапазон ключей | `range a z` |
| `count` | Показать количество ключей | `count` |
| `exit` | Выйти | `exit` |

**Пример сессии:**
> put user:1 Alice
Result: true

> put user:2 Bob
Result: true

> get user:1
Value: Alice

> count
Total keys: 2

> exit
Goodbye!

# Остановка tarantool
docker stop tarantool
docker rm tarantool