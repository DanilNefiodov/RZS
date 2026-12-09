# Магазин відеоігор: два сервіси й синхронізація через outbox

Проєкт поділу застосунку на два мікросервіси. Реалізація — у цій же папці
(`game-catalog-service`, `game-search-service`).

## 1. Межа між сервісами

```mermaid
flowchart LR
    client([Клієнт])
    subgraph catalog["game-catalog-service :8080"]
        api1["/api/games<br/>/api/games/{id}/reviews"]
        relay["OutboxRelay<br/>@Scheduled"]
    end
    subgraph search["game-search-service :8081"]
        api2["/api/search?q="]
        internal["/internal/index"]
    end
    pg[(PostgreSQL<br/>games, outbox)]
    mongo[(MongoDB<br/>reviews)]
    os[(OpenSearch<br/>game-cards)]

    client --> api1
    client --> api2
    api1 --> pg
    api1 --> mongo
    relay -->|читає outbox| pg
    relay -->|PUT / DELETE| internal
    internal --> os
    api2 --> os
```

| | game-catalog-service | game-search-service |
|---|---|---|
| Порт | 8080 | 8081 |
| Роль | джерело правди про ігри | швидкий пошук карток |
| Сховища | PostgreSQL (`games`, `outbox`), MongoDB (`reviews`) | OpenSearch (індекс `game-cards`) |
| Публічні ендпоінти | `GET/POST /api/games`, `GET/PUT/DELETE /api/games/{id}`, `GET/POST /api/games/{id}/reviews` | `GET /api/search?q=...` |
| Внутрішні ендпоінти | — | `PUT /internal/index`, `DELETE /internal/index/{id}` |

Кожен сервіс володіє своїми даними. search-service не читає PostgreSQL каталогу — він тримає
власну копію картки гри в OpenSearch і отримує зміни лише через свій внутрішній API.
catalog-service не пише в OpenSearch напряму — тільки через search-service.

Пошук за відгуками не потрібен, тому відгуки лишаються в каталозі й у search-service не
потрапляють.

## 2. Таблиця `outbox`

| Колонка | Тип | Призначення |
|---|---|---|
| `id` | `bigserial` PK | порядок появи подій; за ним cron обробляє записи |
| `aggregate_id` | `bigint` | id гри, якої стосується подія |
| `type` | `varchar(16)` | `INDEX` — додати або оновити картку; `DELETE` — зняти картку |
| `payload` | `text` | JSON-знімок картки на момент зміни (для `DELETE` — `null`) |
| `created_at` | `timestamptz` | коли сталася зміна |
| `processed` | `boolean`, default `false` | `true` після успішної доставки |
| `attempts` | `int`, default `0` | скільки разів доставка падала |
| `last_error` | `varchar(500)` | текст останньої помилки — щоб бачити, чому подія застрягла |

Частковий індекс `WHERE processed = false` тримає вибірку необроблених подій швидкою, навіть
коли таблиця виросте.

Що кладемо в `payload` — лише поля, потрібні для пошуку й картки в результатах:
```json
{
  "id": 5,
  "title": "Portal 2",
  "developer": "Valve",
  "platform": "PC",
  "genre": "Головоломка",
  "price": 249.00,
  "coverUrl": "/covers/portal-2.jpg",
  "description": "Головоломка з порталами в лабораторіях Aperture Science..."
}
```
Року випуску й вікового рейтингу в картці немає — пошук і список результатів їх не показують.
Повні деталі гри клієнт бере з каталогу за `id`.

## 3. Запис події в транзакції зміни

```mermaid
sequenceDiagram
    participant C as Клієнт
    participant S as GameServiceImpl (@Transactional)
    participant DB as PostgreSQL
    C->>S: POST /api/games
    S->>DB: INSERT INTO games ...
    S->>DB: INSERT INTO outbox (INDEX, payload)
    S-->>C: 201 Created
    Note over S,DB: одна транзакція: обидва INSERT або жодного
```

- `create` і `update` — `save(game)` і запис `INDEX` зі знімком картки;
- `delete` — видалення гри і запис `DELETE` з `aggregate_id`.

Чому одна транзакція. Якщо розділити, можливі два збої:
- гру збережено, а подію — ні (впала програма між двома записами). Пошук ніколи не дізнається
  про гру, і ніхто цього не помітить;
- подію збережено, а гру — ні (транзакцію гри відкотили). У пошуку з'явиться «фантомна» гра.

В одній транзакції PostgreSQL обидва записи атомарні: подія існує тоді й лише тоді, коли
існує зміна.

## 4. Доставка cron-задачею

```mermaid
sequenceDiagram
    participant R as OutboxRelay
    participant DB as PostgreSQL
    participant SS as game-search-service
    participant OS as OpenSearch
    loop кожні 5 с (fixedDelay)
        R->>DB: SELECT * FROM outbox WHERE processed = false ORDER BY id LIMIT 100
        loop для кожної події
            alt INDEX
                R->>SS: PUT /internal/index (payload)
            else DELETE
                R->>SS: DELETE /internal/index/{aggregate_id}
            end
            SS->>OS: index / delete документа
            alt успіх
                R->>DB: processed = true
            else збій
                R->>DB: attempts + 1, last_error; зупинити прохід
            end
        end
    end
```

- `@EnableScheduling` на головному класі й `@Scheduled(fixedDelayString = "${outbox.relay.delay-ms:5000}")`
  на методі `relay()`. `fixedDelay` відлічує паузу від **завершення** попереднього проходу,
  тож два проходи не накладаються. `fixedRate` рахує від **старту** — при повільній доставці
  проходи йшли б упритул.
- Записи беремо порціями по 100 за `id` — у порядку, в якому сталися зміни.
- Позначка `processed = true` ставиться лише після успішної відповіді search-service.
- При збої прохід зупиняється на цій події: інакше пізніша подія тієї ж гри (наприклад, `DELETE`)
  могла б доїхати раніше за попередню (`INDEX`) і порядок змін зламався б. Наступний тик
  почне з тієї ж події.
- Оброблені записи не видаляються одразу — це журнал синхронізації. Їх можна чистити окремою
  задачею, наприклад, старші за 7 днів.

## 5. Компроміси

**Eventual consistency.** Між збереженням гри і її появою в пошуку минає до одного періоду
cron (~5 с) плюс час доставки. Для пошуку в каталозі ігор це прийнятно: покупець не помітить,
що нова гра з'явилась у результатах на кілька секунд пізніше. Неприйнятно це для ціни при
оформленні замовлення і для залишків на складі — такі дані треба читати з каталогу (джерела
правди), а не з пошукової копії. Тому картка в пошуку лише веде на гру, а ціну в кошику бере
каталог.

**Ідемпотентність.** Подія може доїхати двічі: search-service оновив індекс, а відповідь
загубилась або catalog-service впав до `processed = true`. Це безпечно:
- `PUT /internal/index` записує документ з `_id = id гри` — повторний запис дає той самий стан;
- `DELETE /internal/index/{id}` для вже видаленого документа повертає `204` — нічого не змінює.

**Повтор при збої.** Якщо search-service або OpenSearch лежить, події накопичуються як
необроблені й доправляються, коли сервіс підніметься. Нічого не губиться; `attempts` і
`last_error` показують, що доставка буксує.

**Чи вистачає outbox + cron.** Для цього проєкту — так: один споживач (search-service), десятки
змін на день, затримка в секунди прийнятна, а таблиця в PostgreSQL уже є. Брокер (Kafka,
RabbitMQ) знадобиться, якщо з'являться інші споживачі тих самих подій (рекомендації,
аналітика, розсилка про знижки), потік змін виросте до сотень на секунду або знадобиться
доставка з затримкою в мілісекунди. Тоді outbox лишиться, але cron замінить реле, що публікує
події в брокер.
