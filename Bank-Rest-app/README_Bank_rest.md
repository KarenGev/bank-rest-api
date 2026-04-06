# Bank REST API - Система управления банковскими картами
Bank REST API — полнофункциональная RESTful система управления банковскими картами с поддержкой JWT-аутентификации, ролевого доступа, шифрования данных и полной тестовой обвязки.
## Сборка JAR
### В IDE (IntelliJ IDEA / Eclipse)
Maven Panel → Lifecycle → package (двойной клик) Результат: target/bank-rest-api.jar
### Командная строка (требуется Maven)
```bash
# Windows (PowerShell)
mvnw.cmd clean package -DskipTests

# Linux/Mac
./mvnw clean package -DskipTests

# Если mvnw нет:
mvn clean package -DskipTests
````
## Запуск через Docker Compose
```bush
cd bank_rest-main/DockerBankRest
docker-compose up --build -d
# API будет доступно на http://localhost:8080
```
* 1-3 минуты (первый запуск)
* 30 сек - 1 мин (последующие)

## Основные возможности
### ADMIN
- CRUD пользователей<br>
- CRUD карт (всех)<br>
- Блокировка/активация карт<br>
- Просмотр всех карт
### USER
- Просмотр своих карт<br>
- Пополнение баланса<br>
- Переводы между своими картами<br>
- История транзакций<br>
- Блокировка своих карт
## API Документация
* Swagger UI: http://localhost:8080/swagger-ui.html
* OpenAPI: http://localhost:8080/v3/api-docs
## Основные эндпоинты
```markdown
Метод    Эндпоинт                       Описание                Доступ
POST     /auth/login                    Аутентификация          Public
POST     /api/user                      Создать пользователя    ADMIN
GET      /api/user                      Список пользователей    ADMIN
POST     /api/cards                     Создать карту           ADMIN
GET      /api/cards                     Список карт             USER/ADMIN
POST     /api/cards/{id}/topup          Пополнить               USER/ADMIN
POST     /api/transactions/transfer     Перевод                 USER/ADMIN
```
## Технологический стек
* Backend: Spring Boot 3.2.1 + Spring Security + Spring Data JPA
* Database: PostgreSQL + Liquibase
* Auth: JWT + BCrypt
* API Docs: SpringDoc OpenAPI (Swagger)
* Testing: JUnit 5 + MockMvc + H2
* Security: AES-256 шифрование номеров карт
* Deployment: Docker Compose
## Тестирование
* mvn test
* mvn test jacoco:report  
 Отчет: target/site/jacoco/index.html
### Типы тестов:
* Unit тесты контроллеров (MockMvc)
* Интеграционные тесты сервисов (H2)
* Тесты безопасности (роли, JWT)
* Валидация и обработка ошибок
## Безопасность
### Шифрование номеров карт
```declarative
Исходный: 4532 0151 1283 0366
↓ AES-256
Зашифровано: [binary_data]
↓ Хеш: SHA-256
Маска: **** **** **** 0366
```
### Роли доступа
```
ADMIN:  полный доступ
USER:   только свои карты
Public: только /auth/login
```
