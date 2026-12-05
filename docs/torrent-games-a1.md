# Torrent-Games: этап A1

- Добавлены `TorrentGamesClient` с HTTP/POST-поиском DLE, `TorrentGamesParser`, статичное дерево `TorrentGamesCategories` и `TorrentGamesCatalogRepository` с кэшем страниц и torrent-файлов.
- Реализованы листинги, пагинация, годы, поиск, детали, «Топ 100» и `resolveMagnet` через `TorrentMagnet.fromTorrent`; сиды всегда равны нулю.
- Сохранены реальные HTML-фикстуры листинга, деталей, поиска и топа. POST `/index.php?do=search` с `subaction=search&story=...` подтверждён, GET-fallback не потребовался.
- В топе отбрасываются игровые ссылки `/news/`; из 95 кино-ссылок получено 94 уникальные карточки. В `TitleParsing.seriesRegex` включён Unicode-регистр для русских «сезон/серии».
- Проверка: `./gradlew :catalog:test` — успешно, 67 тестов, из них 14 новых.

DI, переключатель источника и изменения UI относятся к следующим этапам и здесь не выполнялись.
