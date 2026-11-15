# Дизайн-документ v2: TV-Flix — второй режим каталога RuTracker

Ветка: `feature/rutracker-mode`
Базовый документ: `/home/evgeny/torrent-aggregator-design.md` (режим rutor.org.in — без изменений)
Статус: структура и разметка **проверены вживую** 15.11.2026 под учёткой пользователя
(Chrome + zapret). Версия 1 документа опиралась на дерево форумов 2016 года —
в этой версии все ID и селекторы актуальные.

## 1. Цели

- Два режима источника каталога: **Rutor** (как сейчас) и **RuTracker** (новый).
  Переключение — в настройках, по умолчанию Rutor.
- Категории фильмов и сериалов — точная копия дерева rutracker.org (§4,
  снято с живого сайта).
- Обогащённый UI для обоих режимов:
  - карточка в сетке: название, год, качество/разрешение, вес, сиды;
  - экран деталей: «Смотреть» + описание, страна, год, жанр,
    продолжительность, режиссёр, актёры, качество, размер, сиды.

## 2. Проверенные факты о доступе (критично для реализации)

### 2.1 Обход блокировки (zapret)

- На машине пользователя уже работает **zapret** (`nfqws`, Linux-инстанс
  `/opt/zapret`, конфиг-списки `/opt/zapret/lists/`). Домены
  `rutracker.org`, `rutracker.net` уже есть в `list-general.txt`.
- Zapret работает на уровне ОС (NFQUEUE), поэтому **встраивать его в
  приложение не нужно**: трафик desktop-приложения (`HttpURLConnection`)
  проходит через nfqws прозрачно — проверено curl'ом, DPI не режет.
- Вывод для дизайна: desktop-версия просто рассчитывает на системный zapret;
  в README добавляем инструкцию «установите zapret и добавьте rutracker.org
  в list-general.txt». Исходники у пользователя:
  `/home/evgeny/Загрузки/zapret-discord-youtube-main` (это Windows-сборка
  с .bat-конфигами; на Linux работает порт из `/opt/zapret`).
- **Android TV — риск**: там zapret нет. Откладываем: для Android-режима
  RuTracker позже добавить прокси-настройку (SOCKS5/HTTP) в NetworkConfig.

### 2.2 Cloudflare Turnstile — главный блокер программного логина

- `rutracker.org` и `rutracker.net` за Cloudflare. Простому HTTP-клиенту
  (curl, HttpURLConnection) на любую страницу — 403 «Just a moment…».
- Встроенный браузер Kimi проходит CF на GET-страницах, но Turnstile
  («Подтвердите, что вы человек») **зацикливается даже при ручном клике** —
  fingerprint автоматизированного браузера забанен. Программный логин
  логин/паролем через POST login.php невозможен ни curl'ом, ни автобраузером.
- **Реальное решение (проверено): в обычном Chrome пользователя сессия
  живёт, Turnstile не появляется.** Значит схема авторизации в приложении —
  **импорт cookies**, а не логин/пароль:
  1. Пользователь логинится в rutracker в своём браузере (обычно уже
     залогинен).
  2. В настройках TV-Flix — поле «Cookies RuTracker»: вставить значения
     `bb_data` и `cf_clearance` (+ автоматом подхватываем User-Agent
     браузера — cf_clearance привязан к UA и IP).
  3. Клиент ходит с этими cookies, пока `cf_clearance` жив (обычно недели-
     месяцы). При 403 — понятная ошибка «обновите cookies» с кнопкой
     в настройки.
- Поля логин/пароль **не храним вообще** — они бесполезны против Turnstile.
  Учётка nataly77 использована только для верификации разделов.

### 2.3 Проверенная разметка (селекторы для парсера)

Список раздела `viewforum.php?f=<id>&start=<n>` (50 тем/страницу):

| Данные | Селектор |
|---|---|
| Строки тем | `tr.hl-tr` |
| Тема (название, t=ID) | `a.tt-text` → `viewtopic.php?t=<id>` |
| Сиды | `span.seedmed b` |
| Личи | `span.leechmed b` |
| Размер | `a.dl-stub` (текст «4.55 GB», href — `dl.php?t=<id>` = скачивание .torrent) |
| Пагинация | `a.pg`, шаг `start=50`, `hasNext` = есть `start=<n> > текущего` |

Страница топика `viewtopic.php?t=<id>`:

| Данные | Селектор |
|---|---|
| Полный заголовок `[год, страна, жанры, качество]` | `h1` |
| Magnet | `a.magnet-link[href^="magnet:"]` — есть у залогиненного |
| Постер | `var.postImg[title]` (внешние хосты: imageban и т.п.) |
| Поля описания | `.post_body` innerText: `Страна:`, `Жанр:`, `Год выпуска:`, `Продолжительность:`, `Режиссер:`, `В ролях:`, `Описание:`, `Тип релиза:`, `Контейнер:`, `Видео:`, `Аудио N:` |

Пример заголовка (реальный): `Миссия невыполнима: … / Mission: Impossible …
(Кристофер Маккуорри / Christopher McQuarrie) [2023, США, боевик, триллер,
приключения, WEB-DLRip-AVC] Dub + MVO …` — год/страна/жанры/качество
парсятся из квадратных скобок; «режиссёр в скобках» перед скобками.

## 3. Дерево категорий (живой снимок 15.11.2026)

ID разделов rutracker **переиспользуются** — f=718 сегодня это «UHD Video»
(в 2016 был подфорум сериала). Поэтому маппинг — только данные
(`RutrackerCategories.kt`), сгенерированные со снимка; сверка с живым
`index.php?c=2` — ручной шаг при обновлении.

### Фильмы (ContentType.MOVIE) — категория c=2 «Кино, Видео и ТВ»

| Раздел | Подразделы (id=название) |
|---|---|
| f=22 Наше кино | 941 Кино СССР; 1666 Детские отечественные; 376 Авторские дебюты; 106 На нац. языках [без перевода] |
| f=7 Зарубежное кино | 187 Классика; 2090 до 1990; 2221 1991–2000; 2091 2001–2005; 2092 2006–2010; 2093 2011–2015; 2200 2016–2020; 1950 2021–2025; 252 2026; 2540 Ближнее зарубежье; 934 Азиатские; 505 Индийское; 212 Сборники |
| f=124 Арт-хаус | 1543 Короткий метр; 1577 Анимация |
| f=93 DVD Video | 905 Классика (DVD); 101 Зарубежное (DVD); 100 Наше кино (DVD); 877 Ближнее зарубежье (DVD); 1576 Азиатские (DVD) |
| f=2198 HD Video | 2199 Классика (HD); 313 Зарубежное (HD); 312 Наше кино (HD); 1247 Ближнее зарубежье (HD); 2201 Азиатские (HD); 2339 Арт-хаус (HD); 140 Индийское (HD) |
| f=718 UHD Video | 775 Классика (UHD); 1457 Зарубежное (UHD); 1940 Наше кино (UHD); 272 Азиатские (UHD); 271 Арт-хаус (UHD) |
| f=4 Мультфильмы | 84 Мультфильмы (UHD); 2343 Отечественные (HD); 930 Иностранные (HD); 208 Отечественные; 539 Отечественные полнометражные; 209 Иностранные; 822 Сборники |
| f=921 Мультсериалы | 815 (SD); 816 (DVD); 1460 (HD); 498 (UHD) |
| f=33 Аниме | 1106 Онгоинги (HD); 1105 Аниме (HD); 599 Аниме (DVD); 1389 Аниме (SD) |

### Сериалы (ContentType.SERIES) — категория c=18 «Сериалы»

| Раздел | Подразделы |
|---|---|
| f=9 Русские сериалы | 812 (UHD); 81 (HD); 920 (DVD) |
| f=189 Зарубежные сериалы | 842 Новинки и в стадии показа; 235 США и Канады; 242 Великобритания; 819 Скандинавские; 1102 Европейские; 489 Ближнего Зарубежья |
| f=2366 Зарубежные сериалы (HD) | 1803 Новинки (HD); 266 США (HD); 193 Великобритания (HD); 1459 Европейские (HD) |
| f=119 Зарубежные сериалы (UHD) | 1171 Новинки (UHD); 1669 США (UHD) |
| f=911 Латинская Америка/Турция/Индия | 704 Турции; 1301 Индии; 1574 С озвучкой |
| f=2100 Азиатские сериалы | 820 (UHD); 915 Корейские; 1242 Корейские (HD); 717 Китайские; 1939 Японские |

Ссылки пользователя подтверждены: c=2 — корень фильмов, f=718 — UHD Video,
f=2198 — HD Video, f=4 — Мультфильмы, f=33 — Аниме.

## 4. Изменения по модулям

### 4.1 shared — модель и контракты

- `CatalogItem` += `originalTitle: String?`, `country: String?`,
  `genres: List<String> = emptyList()`, `durationMinutes: Int?`,
  `director: String?`, `cast: String?`, `qualityLabel: String?`,
  `leeches: Int = 0`.
- `CatalogFilter` += `data class Forum(val forumId: Int, val title: String)`.
- Новое: `enum class CatalogSource { RUTOR, RUTRACKER }`,
  `data class CatalogCategory(forumId: Int, title: String, children: List<CatalogCategory>)`.
- `CatalogRepository` += `suspend fun details(item): CatalogItem = item`,
  `fun categories(type: ContentType): List<CatalogCategory> = emptyList()`.

### 4.2 catalog — Rutracker-стек

- `RutrackerClient`: mirrors (`rutracker.org`, `rutracker.net`),
  **cookie-based auth**: конструктор принимает `cookies: Map<String,String>`
  + `userAgent`; персист в `~/.cache/tv-flix/rutracker-auth.json`.
  403 → `RutrackerAuthExpiredException` (UI ведёт в настройки).
- `RutrackerParser` (fixtures-first, fixtures снимаем с живого сайта):
  `parseForumTopics`, `parseTopicDetails`, `hasNextPage`, общий
  `TitleNormalizer` (год/страна/жанры/качество из `[...]`, режиссёр из `(...)`).
- `RutrackerCatalogRepository : CatalogRepository`: пагинация `start=(page-1)*50`,
  кэш 30 мин, `details()` — догрузка топика, magnet из топика; fallback —
  `dl.php?t=` → `TorrentMagnet.fromTorrent` (cookies дают passkey).
- `CatalogRepositories.create(source, authStore)` — фабрика.

### 4.3 ui-common

- Левая панель: режим RuTracker → дерево категорий (раздел → подраздел)
  вместо «Жанры/Годы».
- Карточка: строка `качество · размер · сиды/личи` («1080p · 4.6 ГБ · 282»).
- DetailsScreen: метаданные (страна, год, жанр, длительность, режиссёр,
  в ролях, качество, размер, сиды) + описание; `details()` при входе.
- SettingsScreen: выбор источника; поле вставки cookies (`bb_data`,
  `cf_clearance`) + User-Agent; кнопка «Проверить доступ» (GET index.php →
  200 = ок, 403 = обновите cookies).

### 4.4 app-desktop / app-android

- `DesktopDependencies`/`AndroidDependencies`: читают источник и cookies из
  настроек, создают репозиторий через фабрику; mock-режим не трогаем.
- README: инструкция по zapret (добавить rutracker.org в list-general.txt)
  и по импорту cookies из браузера.

## 5. План работ по агентам (4 агента, как в базовом документе)

| Агент | Скоуп | Зависимости | Приёмка |
|---|---|---|---|
| **Агент 1: shared** | §4.1: модель, CatalogSource, CatalogCategory, расширение CatalogRepository, обновление моков | — | `:shared:test` зелёный; моки отдают полные метаданные |
| **Агент 2: catalog-rutracker** | §4.2: RutrackerClient (cookies), RutrackerParser, RutrackerCatalogRepository, RutrackerCategories, fixtures, TitleNormalizer | Агент 1 | fixtures-тесты зелёные; `resolveMagnet` через magnet и dl-fallback |
| **Агент 3: ui-common** | §4.3: дерево категорий, карточка «качество·вес·сиды», DetailsScreen с метаданными, SettingsScreen (источник + cookies) | Агент 1 (моки) | ui-тесты; экраны против моков показывают все поля |
| **Агент 4: wiring + E2E** | §4.4: фабрика в app-desktop/app-android, README (zapret, импорт cookies), живой прогон desktop: Rutor → переключение → RuTracker → дерево → детали → стриминг | Агенты 1–3 | `./gradlew build` зелёный; живой сценарий пройден на реальной учётке |

Порядок: 1 → (2 ∥ 3) → 4. Каждый агент — отдельная ветка от
`feature/rutracker-mode`, мердж после зелёной сборки. Агент 4 дополнительно
снимает fixtures с живого сайта для агента 2, если те устареют к моменту
реализации.

## 6. Риски (обновлено)

- ~~Программный логин~~ → заменён импортом cookies (§2.2). Риск: протухание
  `cf_clearance` — лечится повторной вставкой; UI показывает инструкцию.
- Rutracker переиспользует/меняет ID разделов (доказано: f=718) — маппинг
  данными + fixtures-тесты.
- Постеры на внешних хостах — Coil как есть, placeholder при ошибке.
- Android TV без zapret — RuTracker-режим там может не открыться; v2 — прокси.
- Юридика и sideload — как в базовом документе.

Статус 15.11.2026 (агент 4): wiring реализован — фабрика CatalogRepositories в app-desktop/app-android, персист настроек (properties на desktop, SharedPreferences на Android), горячая смена репозитория через SwitchableCatalogRepository, accessChecker через GET index.php, README с zapret/импортом cookies; осталось — живой E2E-прогон.

Статус 15.11.2026 (окно входа): реализован вход через встроенный браузер JCEF (Chromium, me.friwi:jcefmaven:152.0.6) — app-desktop `com.tvflix.desktop.rutracker.RutrackerLoginWindow`: модальное JCEF-окно на login.php, поллинг CefCookieManager до появления bb_data/bb_session, захват cf_clearance и User-Agent (фиксированный Chrome/152 UA, выставляется через CefSettings.user_agent), нативы в ~/.cache/tv-flix/jcef. В настройках (RUTRACKER) — кнопка «Войти через браузер» (только desktop, ui-common получает onBrowserLogin: (() -> Unit)? = null), ручной ввод cookies сохранён как fallback. Осталось — живой E2E-прогон окна входа пользователем.
