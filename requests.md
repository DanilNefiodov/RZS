# Приклади запитів — Магазин відеоігор

Модуль 1 (розділи 1–8): CRUD, валідація, помилки. Модуль 2 (розділи 9–14): PostgreSQL,
пагінація і сортування, SQL-view, збережена функція, повнотекстовий пошук, відгуки в MongoDB.
Модуль 3 (розділ 15): пошук через OpenSearch.

Спершу PostgreSQL, MongoDB і OpenSearch, потім бекенд (порт 8080):

```bash
docker compose up -d
./mvnw spring-boot:run
```

Приклади нижче — для **чистої бази**: Liquibase додає 28 стартових ігор з id 1–28
(25 — changeSet `002-seed-games`, ще 3 — окремий changeSet `004-seed-more-games`;
повністю скинути базу: `docker compose down -v`).

Команди нижче запускати **з папки проєкту**. Кожна команда — в один рядок, тож вона
працює і в bash, і в `cmd`, і в PowerShell. У PowerShell пишіть `curl.exe` замість `curl`.

| # | Операція | Метод і шлях | Успіх | Помилка |
|---|---|---|---|---|
| 1 | Перелік ігор | `GET /api/games` | 200 | — |
| 2 | Фільтр за жанром | `GET /api/games?genre=...` | 200 | — |
| 3 | Одна гра | `GET /api/games/{id}` | 200 | 404 |
| 4 | Створити | `POST /api/games` | 201 | — |
| 5 | Оновити | `PUT /api/games/{id}` | 200 | 404 |
| 6 | Видалити | `DELETE /api/games/{id}` | 204 | 404 |
| 7 | Невалідні дані | `POST` / `PUT` з порушенням правил | — | 400 |
| 9 | Сторінка переліку | `GET /api/games/page?page=&size=&sort=` | 200 | 400 |
| 10 | Сторінка з фільтром | `GET /api/games/page?genre=&platform=` | 200 | — |
| 11 | Бюджетні ігри (VIEW) | `GET /api/games/budget` | 200 | — |
| 12 | Кількість за жанром (функція) | `GET /api/games/count?genre=...` | 200 | 400 |
| 13 | Повнотекстовий пошук | `GET /api/games/search?q=...` | 200 | — |
| 14 | Відгуки (MongoDB) | `/api/games/{id}/reviews`, `/api/reviews/...` | 200, 201, 204 | 400, 404 |
| 15 | Пошук через OpenSearch | `GET /api/games/search?q=...&mode=opensearch` | 200 | 400 |

> **Кирилиця і Windows.** Якщо писати кирилицю прямо в команді `curl`, Windows може
> передати її не в UTF-8 — сервер відповість `400` або нічого не знайде. Тому:
> - у фільтрі жанр закодовано (`%D0%A8%D1%83%D1%82%D0%B5%D1%80` = `Шутер`);
>   у браузері можна писати просто `?genre=Шутер` — він закодує сам;
> - тіла запитів `POST`/`PUT` лежать у файлах [`requests/new-game.json`](requests/new-game.json)
>   та [`requests/update-game.json`](requests/update-game.json) (UTF-8).

---

## 1. Перелік ігор

```bash
curl http://localhost:8080/api/games
```

Очікувано `200` і масив усіх карток (на чистій базі — 28):
```json
[
  { "id": 1, "title": "S.T.A.L.K.E.R. 2: Heart of Chornobyl", "platform": "PC", "price": 1299.00, "coverUrl": "/covers/stalker-2.jpg" },
  { "id": 2, "title": "Metro Exodus", "platform": "PlayStation 5", "price": 649.00, "coverUrl": "/covers/metro-exodus.jpg" }
]
```

---

## 2. Фільтр за жанром

```bash
curl "http://localhost:8080/api/games?genre=%D0%A8%D1%83%D1%82%D0%B5%D1%80"
```

Очікувано `200` і лише шутери (S.T.A.L.K.E.R. 2, Metro Exodus, Halo Infinite, DOOM Eternal). Регістр не важливий:
`шутер` і `Шутер` дають той самий результат. Без параметра `genre` повертаються всі ігри.

---

## 3. Одна гра з деталями

```bash
curl http://localhost:8080/api/games/1
```

Очікувано `200`:
```json
{
  "id": 1,
  "title": "S.T.A.L.K.E.R. 2: Heart of Chornobyl",
  "developer": "GSC Game World",
  "price": 1299.00,
  "releaseYear": 2024,
  "platform": "PC",
  "genre": "Шутер",
  "ageRating": 18,
  "coverUrl": "/covers/stalker-2.jpg",
  "description": "Шутер з елементами виживання у відкритому світі Чорнобильської зони відчуження."
}
```

Неіснуюча гра → `404` з тілом помилки (див. розділ 8):
```bash
curl -i http://localhost:8080/api/games/999
```
```json
{ "status": 404, "error": "Not Found", "message": "Гру з id=999 не знайдено", "details": [] }
```

---

## 4. Створити гру → 201

```bash
curl -i -X POST http://localhost:8080/api/games -H "Content-Type: application/json" --data-binary "@requests/new-game.json"
```

Очікувано `HTTP/1.1 201` і створена гра з новим `id` (на чистій базі після 28 стартових — `29`):
```json
{ "id": 29, "title": "Hollow Knight", "developer": "Team Cherry", "price": 349.00, "...": "..." }
```

`id` у тілі запиту не передається — його генерує база даних (identity-колонка).

---

## 5. Оновити гру → 200 / 404

```bash
curl -i -X PUT http://localhost:8080/api/games/2 -H "Content-Type: application/json" --data-binary "@requests/update-game.json"
```

Очікувано `HTTP/1.1 200` і гра з тим самим `id: 2`, але новими полями
(`"title": "Metro Exodus Gold Edition"`, `"price": 899.00`).

Оновлення неіснуючої гри → `404`:
```bash
curl -i -X PUT http://localhost:8080/api/games/999 -H "Content-Type: application/json" --data-binary "@requests/update-game.json"
```

---

## 6. Видалити гру → 204 / 404

```bash
curl -i -X DELETE http://localhost:8080/api/games/5
```

Очікувано `HTTP/1.1 204` без тіла. Повторне видалення тієї ж гри (або неіснуючої) → `404`:
```bash
curl -i -X DELETE http://localhost:8080/api/games/5
```

---

## 7. Невалідні дані → 400

Тіло `POST`/`PUT` перевіряється (`@Valid` у контролері, правила в `GameRequest`):

| Поле | Правило |
|---|---|
| `title`, `developer`, `platform`, `genre` | не порожні (`@NotBlank`) |
| `price` | обов'язкова й більша за 0 (`@NotNull`, `@Positive`) |
| `releaseYear` | більший за 0 (`@Positive`) |
| `ageRating` | від 0 до 18 (`@Min`, `@Max`) |

Файл [`requests/invalid-game.json`](requests/invalid-game.json) порушує одразу чотири правила
(порожні назва й жанр, від'ємна ціна, вік 21):

```bash
curl -i -X POST http://localhost:8080/api/games -H "Content-Type: application/json" --data-binary "@requests/invalid-game.json"
```

Очікувано `HTTP/1.1 400`, гра **не** створюється, у `details` — усі порушені правила:
```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Помилка валідації вхідних даних",
  "details": [
    "ageRating: вікове обмеження не більше 18",
    "genre: жанр обов'язковий",
    "price: ціна має бути додатною",
    "title: назва обов'язкова"
  ]
}
```

Ті самі правила діють для `PUT`.

---

## 8. Формат помилок

Усі помилки API повертаються в одному форматі (`ErrorResponse`, формує `GlobalExceptionHandler`):

| Поле | Зміст |
|---|---|
| `status` | HTTP-код (`404`, `400`) |
| `error` | назва коду (`Not Found`, `Bad Request`) |
| `message` | що сталося, українською |
| `details` | перелік проблем валідації (для інших помилок — порожній) |

| Ситуація | Приклад | Код |
|---|---|---|
| Гри з таким id немає | `GET`/`PUT`/`DELETE /api/games/999` | 404 |
| Тіло не пройшло валідацію | `POST` з [`requests/invalid-game.json`](requests/invalid-game.json) | 400 |
| Id — не число | `curl -i http://localhost:8080/api/games/abc` | 400 |
| Зламаний JSON або текст замість числа | `{"title":` або `"price": "дешево"` | 400 |
| Сортування за невідомим полем | `GET /api/games/page?sort=foo` | 400 |
| Немає обов'язкового параметра | `GET /api/games/count` | 400 |

> Дані зберігаються в PostgreSQL і **переживають перезапуск** застосунку: створена гра
> (розділ 4) після `Ctrl+C` і повторного `./mvnw spring-boot:run` лишається на місці.

---

## 9. Сторінка переліку (пагінація і сортування)

Параметри: `page` — номер з 0 (типово `0`), `size` — розмір (типово `10`),
`sort=поле,asc|desc` (типово `id,asc`). Відповідь — `PageDto`: вміст сторінки + метадані.

**Перша сторінка** (`page=0`):
```bash
curl "http://localhost:8080/api/games/page?page=0&size=10"
```
```json
{
  "content": [
    { "id": 1, "title": "S.T.A.L.K.E.R. 2: Heart of Chornobyl", "platform": "PC", "price": 1299.00, "coverUrl": "/covers/stalker-2.jpg" },
    { "id": 2, "title": "Metro Exodus", "platform": "PlayStation 5", "price": 649.00, "coverUrl": "/covers/metro-exodus.jpg" },
    "... ще 8 карток, id 3–10 ..."
  ],
  "page": 0, "size": 10, "totalElements": 28, "totalPages": 3
}
```

**Друга сторінка** (`page=1`) — інші ігри, ті самі метадані:
```bash
curl "http://localhost:8080/api/games/page?page=1&size=10"
```
```json
{
  "content": [
    { "id": 11, "title": "Hades", "platform": "Nintendo Switch", "price": 459.00, "coverUrl": "/covers/hades.jpg" },
    { "id": 12, "title": "Celeste", "platform": "PC", "price": 399.00, "coverUrl": "/covers/celeste.jpg" },
    "... ще 8 карток, id 13–20 ..."
  ],
  "page": 1, "size": 10, "totalElements": 28, "totalPages": 3
}
```

Третя сторінка (`page=2`) неповна — 8 карток (id 21–28).

**Сортування** — 5 найдорожчих ігор:
```bash
curl "http://localhost:8080/api/games/page?size=5&sort=price,desc"
```
Очікувано: Zelda (1999.00), EA Sports FC 25 (1899.00), Gran Turismo 7 (1699.00),
Baldur's Gate 3 (1599.00), Super Mario Odyssey (1599.00); `"totalPages": 6`. При однаковій
ціні порядок визначає `id` (сервіс завжди додає його останнім ключем сортування).

Невідоме поле сортування → `400`:
```bash
curl -i "http://localhost:8080/api/games/page?sort=foo"
```
```json
{ "status": 400, "error": "Bad Request", "message": "Неможливо сортувати за полем 'foo'. Дозволені поля: id, title, developer, price, releaseYear, platform, genre, ageRating", "details": [] }
```

---

## 10. Сторінка з фільтрами

Фільтри `genre` і `platform` опційні, без урахування регістру, застосовуються **до** поділу на
сторінки (`totalElements` рахує лише відфільтровані).

Ігри для PC, друга сторінка по 3:
```bash
curl "http://localhost:8080/api/games/page?platform=PC&size=3&page=1"
```
Очікувано: Baldur's Gate 3, Terraria, Celeste; `"totalElements": 11, "totalPages": 4`.

Рольові ігри, найновіші спершу (`Рольова гра` закодовано):
```bash
curl "http://localhost:8080/api/games/page?genre=%D0%A0%D0%BE%D0%BB%D1%8C%D0%BE%D0%B2%D0%B0%20%D0%B3%D1%80%D0%B0&sort=releaseYear,desc"
```
Очікувано 5 ігор: Baldur's Gate 3 (2023), Elden Ring (2022), Cyberpunk 2077 (2020),
Disco Elysium (2019), The Witcher 3 (2015).

---

## 11. Бюджетні ігри — SQL-view `budget_games`

View створює міграція `003-view-and-function.yaml`:
`SELECT id, title, platform, price, cover_url FROM games WHERE price < 500`.
Застосунок читає його нативним запитом.

```bash
curl http://localhost:8080/api/games/budget
```
Очікувано `200` і 7 карток від найдешевшої: Terraria (199.00), Portal 2 (249.00),
Stardew Valley (279.00), Celeste (399.00), Disco Elysium (399.00), Hades (459.00),
The Witcher 3 (499.00).

---

## 12. Кількість ігор жанру — збережена функція `count_games_by_genre`

Функцію створює та сама міграція; рахує сама база даних (`SELECT count_games_by_genre('Шутер')`).

```bash
curl "http://localhost:8080/api/games/count?genre=%D0%A8%D1%83%D1%82%D0%B5%D1%80"
```
```json
{ "genre": "Шутер", "count": 4 }
```

Без параметра `genre` → `400`:
```bash
curl -i http://localhost:8080/api/games/count
```
```json
{ "status": 400, "error": "Bad Request", "message": "Не передано обов'язковий параметр 'genre'", "details": [] }
```

---

## 13. Повнотекстовий пошук

Міграція `005-fts-search-vector.yaml` додає до `games` стовпець `search_vector` (`tsvector` з назви
й опису), GIN-індекс і тригер, що оновлює вектор при `INSERT`/`UPDATE`. Пошук — нативний запит
з `plainto_tsquery('simple', :q)`, оператором `@@` і сортуванням за `ts_rank`.

Пошук за словом (`виживання`):
```bash
curl "http://localhost:8080/api/games/search?q=%D0%B2%D0%B8%D0%B6%D0%B8%D0%B2%D0%B0%D0%BD%D0%BD%D1%8F"
```
Очікувано 2 гри: S.T.A.L.K.E.R. 2 і Frostpunk — у їхніх описах є слово `виживання`.
Minecraft (`...та виживати`) не потрапляє: пошук іде за словами, а не за підрядком.

Кілька слів звужують результат — лише ігри, де є всі слова (`відкритому світі`):
```bash
curl "http://localhost:8080/api/games/search?q=%D0%B2%D1%96%D0%B4%D0%BA%D1%80%D0%B8%D1%82%D0%BE%D0%BC%D1%83%20%D1%81%D0%B2%D1%96%D1%82%D1%96"
```
Очікувано 6 ігор: S.T.A.L.K.E.R. 2, The Witcher 3, Elden Ring, Forza Horizon 5,
The Legend of Zelda, Ghost of Tsushima.

Без `q` або з порожнім `q` — порожній масив `[]`.

---

## 14. Відгуки до гри (MongoDB)

Відгуки зберігаються в колекції `reviews` MongoDB; `gameId` посилається на гру в PostgreSQL.

| Операція | Метод і шлях | Успіх | Помилка |
|---|---|---|---|
| Відгуки гри (найновіші спершу) | `GET /api/games/{id}/reviews` | 200 | 404 |
| Відгуки з оцінкою від N | `GET /api/games/{id}/reviews?minRating=N` | 200 | 404 |
| Додати відгук | `POST /api/games/{id}/reviews` | 201 | 400, 404 |
| Один відгук | `GET /api/reviews/{reviewId}` | 200 | 404 |
| Відповісти на відгук | `POST /api/reviews/{reviewId}/replies` | 201 | 400, 404 |
| Відгуки, де відповідав автор | `GET /api/reviews?replyAuthor=...` | 200 | 400 |
| Видалити відгук | `DELETE /api/reviews/{reviewId}` | 204 | 404 |

Додати відгук (тіло у файлі [`requests/new-review.json`](requests/new-review.json)):
```bash
curl -i -X POST http://localhost:8080/api/games/1/reviews -H "Content-Type: application/json" --data-binary "@requests/new-review.json"
```
```json
{ "id": "6750c0e1a3b2c41d2f0e9a11", "gameId": 1, "author": "Олена", "rating": 5, "text": "Атмосфера Зони передана чудово", "createdAt": "2026-12-09T10:15:30.123Z", "replies": [] }
```
Далі в прикладах `6750c0e1a3b2c41d2f0e9a11` — це `id` з відповіді; у вас він буде іншим.

Перелік відгуків (найновіші спершу) і лише з оцінкою від 4:
```bash
curl http://localhost:8080/api/games/1/reviews
```
```bash
curl "http://localhost:8080/api/games/1/reviews?minRating=4"
```

Відгук до неіснуючої гри → `404`, нічого не зберігається:
```bash
curl -i -X POST http://localhost:8080/api/games/999/reviews -H "Content-Type: application/json" --data-binary "@requests/new-review.json"
```
```json
{ "status": 404, "error": "Not Found", "message": "Гру з id=999 не знайдено", "details": [] }
```

Порожній текст і оцінка 6 → `400` (тіло у файлі [`requests/bad-review.json`](requests/bad-review.json)):
```bash
curl -i -X POST http://localhost:8080/api/games/1/reviews -H "Content-Type: application/json" --data-binary "@requests/bad-review.json"
```
```json
{ "status": 400, "error": "Bad Request", "message": "Помилка валідації вхідних даних", "details": ["rating: оцінка від 1 до 5", "text: текст відгуку обов'язковий"] }
```

### Відповіді — вкладені документи

Відповідь зберігається масивом `replies` усередині документа відгуку, без окремої колекції
(тіло у файлі [`requests/new-reply.json`](requests/new-reply.json)):
```bash
curl -i -X POST http://localhost:8080/api/reviews/6750c0e1a3b2c41d2f0e9a11/replies -H "Content-Type: application/json" --data-binary "@requests/new-reply.json"
```
```json
{ "id": "6750c0e1a3b2c41d2f0e9a11", "gameId": 1, "author": "Олена", "rating": 5, "text": "Атмосфера Зони передана чудово", "createdAt": "2026-12-09T10:15:30.123Z", "replies": [ { "author": "Тарас", "text": "Повністю згоден, особливо звук", "createdAt": "2026-12-09T10:20:01.456Z" } ] }
```

Запит за вкладеним полем `replies.author` — відгуки, де відповідав Тарас
(`%D0%A2%D0%B0%D1%80%D0%B0%D1%81` = `Тарас`):
```bash
curl "http://localhost:8080/api/reviews?replyAuthor=%D0%A2%D0%B0%D1%80%D0%B0%D1%81"
```

### Видалення

```bash
curl -i -X DELETE http://localhost:8080/api/reviews/6750c0e1a3b2c41d2f0e9a11
```
Перший раз → `204`, повторно → `404` з `"Відгук з id=6750c0e1a3b2c41d2f0e9a11 не знайдено"`.

---

## 15. Пошук через OpenSearch

Потрібен запущений OpenSearch (`docker compose up -d`). При старті застосунок індексує всі
ігри в індекс `games`; нові й змінені ігри індексуються одразу.

Рушій живий і документи є:
```bash
curl http://localhost:9200/_cluster/health
```
```bash
curl http://localhost:9200/games/_count
```
Очікувано `"count": 28`.

Той самий ендпоінт, режим `opensearch`. Останнє слово запиту — префікс, тож спрацьовує і
недописане слово:
```bash
curl "http://localhost:8080/api/games/search?q=witch&mode=opensearch"
```
Очікувано The Witcher 3: Wild Hunt.

Пошук також іде за розробником:
```bash
curl "http://localhost:8080/api/games/search?q=valve&mode=opensearch"
```
Очікувано Portal 2.

Для порівняння — той самий запит у Postgres FTS не знайде нічого, бо `witch` не є цілим словом:
```bash
curl "http://localhost:8080/api/games/search?q=witch&mode=fts"
```

Невідомий режим → `400`:
```bash
curl -i "http://localhost:8080/api/games/search?q=witch&mode=magic"
```
```json
{ "status": 400, "error": "Bad Request", "message": "Невідомий режим пошуку 'magic'. Дозволені: fts, opensearch", "details": [] }
```

Документ гри напряму з рушія:
```bash
curl http://localhost:9200/games/_doc/5
```
