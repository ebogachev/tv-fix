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
