# Fixtures для парсера rutor

Тесты используют только локальные файлы и не обращаются к сети.

14.11.2026 с браузерным User-Agent скачаны реальные страницы `rutor.org.in`:

- `top-new.html` — `/filmi/novinki-filmy/`, 24 раздачи;
- `movies-year.html` — `/filmi/`, 24 раздачи;
- `series-year.html` — `/filmi/serialy/`, 24 раздачи;
- `details.html` — `/filmi/95615-dexter-resurrection-2026-rutor-1112201.html`.

В каталогах используются строки `tr.release-row`: дата в `.release-day`, ссылка и название
в `.dtitle a`, тип в `.release-kind`, размер в `.release-size`, пиры в `.lead`/`.sead`.
На момент скачивания счётчики пиров содержат `—`, а magnet-ссылок в списках нет. На странице
раздачи есть кнопки `.rutor-torrent-button` для скачивания torrent; magnet строится по SHA-1
info-hash из torrent-файла. Локальный пример `.torrent` в репозиторий не включён.

`titles.txt` содержит 30 строк: 20 синтетических названий для дополнительных regex-кейсов
и 10 реальных названий из скачанных каталогов.
