# Fixtures для парсеров каталогов

Тесты используют только локальные файлы и не обращаются к сети.

14.11.2026 с браузерным User-Agent скачаны реальные страницы и ответы `rutor.org.in`:

- `top-new.html` — `/filmi/novinki-filmy/`, 24 раздачи;
- `movies-year.html` — `/filmi/`, 24 раздачи;
- `series-year.html` — `/filmi/serialy/`, 24 раздачи;
- `movies-page-2.html` — `/filmi/page/2/`, 19 фильмов и 5 сериалов, есть следующая страница;
- `series-page-2.html` — `/filmi/serialy/page/2/`, 24 сериала, есть следующая страница;
- `genre-page-38.html` — `/filmi/boeviki/page/38/`, 15 фильмов и 2 сериала, следующей страницы нет;
- `top-page-13.html` — `/filmi/novinki-filmy/page/13/`, 11 фильмов, следующей страницы нет;
- `search.html` — DLE-поиск `/index.php?do=search&subaction=search&story=MobLand`, один сериал;
- `peer-stats.json` — AJAX `/index.php?controller=ajax&mod=rutor_peer_stats&news_ids=...`, статистика 20 раздач;
- `details.html` — `/filmi/95615-dexter-resurrection-2026-rutor-1112201.html`.

В каталогах используются строки `tr.release-row`: дата в `.release-day`, ссылка и название
в `.dtitle a`, тип в `.release-kind`, размер в `.release-size`, постер в `.release-poster img`,
пиры в `.lead`/`.sead`. Следующая страница определяется по ссылке в `.pagination-next`.
DLE-поиск использует `article.search-result`, название в `.search-result-content h2 a`,
постер в `.search-result-poster img`, размер и дату в `.search-result-meta`.

На момент скачивания счётчики пиров в HTML содержат `—`, актуальные сиды загружаются одним
AJAX-запросом на пакет newsId. Magnet-ссылок в списках нет. На странице раздачи есть кнопки
`.rutor-torrent-button` для скачивания torrent; magnet строится по SHA-1 info-hash из
torrent-файла. Локальный пример `.torrent` в репозиторий не включён.

`titles.txt` содержит 30 строк: 20 синтетических названий для дополнительных regex-кейсов
и 10 реальных названий из скачанных каталогов.

## Torrent-Games

05.12.2026 с браузерным User-Agent скачаны реальные страницы `torrent-games.games`:

- `torrent-games/movies.html` — `/load/movieee/`, 24 карточки, есть следующая страница;
- `torrent-games/new.html` — `/load/novinki_filmyy/`, 24 карточки, есть следующая страница;
- `torrent-games/details.html` — `/load/movieee/119225-begemot-behemoth-2026-ts-1080p.html`;
- `torrent-games/search.html` — результат POST DLE-поиска по запросу «Бегемот»;
- `torrent-games/top-100.html` — `/topmoviee1.html`, 100 мест, из них 5 игровых ссылок.

Карточки находятся в `a.poster-item`, размер — в `.item__label`, постер — в `img`.
На странице деталей используются `.page__poster`, `.page__list` и `.page__text.full-text`,
torrent-ссылка находится в `#page__dl`. Тесты используют только локальные файлы.
