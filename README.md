# TV-Flix

Агрегатор фильмов и сериалов для Android TV и Linux: каталог из торрент-раздач
(rutor.org.in), стриминг через встроенный TorrServe-движок с предзагрузкой кэша,
воспроизведение в VLC. Дизайн-документ: /home/evgeny/torrent-aggregator-design.md

## Модули

| Модуль | Назначение | Статус |
|---|---|---|
| `shared` | Контракты: CatalogRepository, EngineRepository, Player, CachePolicy, моки | готов |
| `catalog` | Парсер rutor (fixtures-first, без сети в тестах) | агент 1 |
| `engine` | Обёртка TorrServe Server API (референс: TorrServe-MatriX) | агент 2 |
| `ui-common` | Общие экраны/ViewModel (Compose) | агент 3 |
| `app-android` | Android TV приложение (Compose for TV, VLC intent) | агент 3 |
| `app-desktop` | Linux-приложение (Compose Desktop, vlcj/mpv) | агент 4 |

## Сборка

```bash
# Java 11 из системы
./gradlew build
```

Модули ui-common/app-* пока не подключены к settings.gradle.kts — их создают агенты.

## Порядок агентов

1. Агент 1 (catalog) и агент 2 (engine) — параллельно, промпты в дизайн-документе.
2. Агент 3 (ui-common + app-android) — против моков из shared.
3. Агент 4 (app-desktop) — после мержа 1–3.

Каждый агент работает в отдельной ветке; мердж только после зелёных тестов/сборки.

## Режим RuTracker

Кроме Rutor приложение умеет каталог rutracker.org: переключение —
Настройки → «Источник каталога». Дизайн: `docs/design-rutracker-mode.md`.

### Требование: zapret

Домен rutracker.org заблокирован на уровне провайдера (DPI), поэтому нужен
системный **zapret**, работающий прозрачно для приложения:

- Linux: установленный zapret (`nfqws`, например `/opt/zapret`); домены
  `rutracker.org` и `rutracker.net` должны быть в
  `/opt/zapret/lists/list-general.txt`.
- Windows: сборка zapret-discord-youtube с теми же доменами в
  `list-general.txt`.

Встраивать обход в приложение не требуется — трафик идёт через nfqws.

### Импорт cookies

Программного логина нет: rutracker защищён Cloudflare Turnstile, поэтому
авторизация — импортом cookies из браузера:

1. Залогиньтесь на rutracker.org в обычном браузере (обычно сессия уже есть).
2. Откройте DevTools (F12) → Application (Хранилище) → Cookies →
   `https://rutracker.org` и скопируйте значения `bb_data`
   (или `bb_session`) и `cf_clearance`.
3. Во вкладке Network DevTools откройте любой запрос и скопируйте заголовок
   **User-Agent** браузера — `cf_clearance` привязан к нему.
4. Вставьте `bb_data`, `cf_clearance` и User-Agent в Настройки TV-Flix
   (раздел RuTracker) и нажмите «Проверить доступ».

### Протухание cookies

`cf_clearance` живёт обычно недели–месяцы. Если каталог/проверка доступа
начали возвращать **403** — повторите импорт: обновите cookies в браузере
и вставьте свежие значения в настройки.

### Ограничение Android TV

На Android TV системного zapret нет, поэтому режим RuTracker там может не
открыться (DPI провайдера режет соединение). Планируется настройка прокси
(SOCKS5/HTTP) в NetworkConfig.
