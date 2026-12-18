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

Для запуска Gradle нужен JDK 17, для текущего `jvmToolchain(11)` — JDK 11.
Полная сборка также требует Android SDK 35. Пути к JDK задаются через
`JAVA_HOME` и настройки toolchain, а не через абсолютные пути в репозитории.

```bash
# Linux / macOS
./gradlew build
```

```bat
rem Windows
gradlew.bat build
```

## Установка на Windows

Сборка установщика на Windows x86_64:

```bat
gradlew.bat :app-desktop:packageExe
```

Файл: `app-desktop/build/compose/binaries/main/exe/tv-flix-1.0.0.exe`.
Установщик содержит Java и TorrServer; системная Java не требуется. Для
воспроизведения установите VLC или mpv. Настройки хранятся в `%APPDATA%\TV-Flix`,
кэш и журналы — в `%LOCALAPPDATA%\TV-Flix`.

## Запуск на Ubuntu

Готовый архив для Ubuntu лежит в репозитории:
`releases/ubuntu/tv-flix-ubuntu-x86_64.tar.gz`. Он содержит приложение, Java и
TorrServer; системная JDK не требуется.

```bash
mkdir -p ~/Applications
curl -L https://github.com/ebogachev/tv-fix/raw/refs/heads/master/releases/ubuntu/tv-flix-ubuntu-x86_64.tar.gz -o /tmp/tv-flix-ubuntu.tar.gz
tar -xzf /tmp/tv-flix-ubuntu.tar.gz -C ~/Applications
~/Applications/tv-flix/tv-flix.sh
```

Для воспроизведения установите VLC или mpv, например `sudo apt install vlc`.

## Установка на Steam Deck

Готовый исполняемый архив лежит в репозитории:
`releases/steam-deck/tv-flix-steam-deck-x86_64.tar.gz`. Он содержит приложение,
Java и TorrServer: JDK и `sudo` на Steam Deck не нужны. Для воспроизведения
установите VLC или mpv через Discover.

В Desktop Mode откройте Konsole и выполните:

```bash
mkdir -p /home/deck/Applications
curl -L https://github.com/ebogachev/tv-fix/raw/refs/heads/master/releases/steam-deck/tv-flix-steam-deck-x86_64.tar.gz -o /tmp/tv-flix.tar.gz
tar -xzf /tmp/tv-flix.tar.gz -C /home/deck/Applications
```

Запуск: `/home/deck/Applications/tv-flix/tv-flix.sh`. Для запуска из Game Mode
выберите в Steam **Игры → Добавить стороннюю игру** и укажите этот скрипт.
TV-Flix появится в разделе «Не в Steam». Настройки и кэш сохраняются в
`~/.cache/tv-flix`. Подробнее: `app-desktop/STEAM-DECK.md`.

### Сборка пакета из исходников

На компьютере с Linux x86_64:

```bash
./gradlew :app-desktop:packageSteamDeck
```

Файл появится по пути
`app-desktop/build/steam-deck/tv-flix-steam-deck-x86_64.tar.gz`.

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

### Вход через браузер (desktop)

Программного логина нет: rutracker защищён Cloudflare Turnstile, поэтому
авторизация — через встроенный браузер:

1. В Настройках выберите источник **RuTracker** и нажмите
   **«Войти через браузер»**.
2. Откроется окно встроенного Chromium (при первом запуске скачивается
   ~150 МБ нативного браузера в `~/.cache/tv-flix/jcef` на Linux или
   `%LOCALAPPDATA%\TV-Flix\Cache\jcef` на Windows — дождитесь загрузки).
3. Залогиньтесь на rutracker.org как обычно, включая проверку Cloudflare
   Turnstile.
4. После входа окно закроется само: приложение заберёт cookies
   (`bb_data`/`bb_session`, `cf_clearance`) и User-Agent и заполнит поля
   настроек. Нажмите «Проверить доступ».

### Импорт cookies вручную (запасной вариант)

Если встроенный браузер недоступен, вставьте cookies вручную:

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
начали возвращать **403** — повторите вход: нажмите «Войти через браузер»
(или обновите cookies вручную) и проверьте доступ.

### Ограничение Android TV

На Android TV системного zapret нет, поэтому режим RuTracker там может не
открыться (DPI провайдера режет соединение). Планируется настройка прокси
(SOCKS5/HTTP) в NetworkConfig.
