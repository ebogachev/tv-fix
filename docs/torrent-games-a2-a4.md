# Torrent-Games: этапы A2–A4

- Добавлен `CatalogSource.TORRENTGAMES`, factory, DI desktop/Android и ветка `resolveMagnet`; источник по умолчанию теперь Torrent-Games, отображаемое имя — «Torrent-Games».
- Категории загружаются для любого источника: Rutor получает плоское дерево из `CatalogGenre`, Torrent-Games — сгруппированное дерево, «Топ 100» работает через `CatalogFilter.Forum(35, "Топ 100")`.
- Последние источник, тип контента и фильтр сохраняются в desktop properties и Android SharedPreferences. Метрики пиров скрываются при нулевых seeds/leeches.
- Исправлены два найденных при ручной проверке дефекта: gzip-ответы torrent-games.games декодируются в клиенте; после swap репозитория категории синхронизируются через `syncSource`, поэтому возврат Rutor → Torrent-Games не оставляет пустое дерево.
- Проверка: `./gradlew :catalog:test :shared:test build` — успешно. Desktop: новинки, детали, magnet, preload TorrServer, воспроизведение через stream URL, переключение источников, сериалы, жанры и «Топ 100» прошли. VLC в snap на этой машине не стартует из-за capability `cap_dac_override`, поэтому фактическое воспроизведение проверено через системный Totem с тем же stream URL. UI-поиск открывался; сам поиск подтверждён живым POST DLE и unit-тестом.
