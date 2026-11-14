# Задача агента 3 — Android TV UI

Работать только в модулях `ui-common` и `app-android`. Создать их как gradle-модули
и добавить в `settings.gradle.kts`. Работать ТОЛЬКО против моков
`com.tvflix.shared.mock.MockCatalogRepository` и `MockEngineRepository`.

Дизайн-документ: /home/evgeny/torrent-aggregator-design.md, раздел 5 (UX-поток).

Экраны (Jetpack Compose for TV):
1. Главный: левая панель «Фильмы»/«Сериалы», раскрывающийся список «Новинки»
   (по умолчанию) + годы по убыванию; справа сетка постеров, D-pad фокус.
2. Карточка: описание, сиды, размер, качество, кнопка «Смотреть».
3. Диалог «Загрузка кэша»: спиннер + прогресс из `EngineRepository.preloadProgress`.
4. Настройки: переключатель «Авто кэш (по размеру файла)» (по умолчанию ON),
   слайдер 16–512 МБ (активен при OFF), пункт «Свободно на диске».
   Итоговый размер считать через `CachePolicy.resolve`.
5. Запуск VLC через intent со `streamUrl`; fallback — ExoPlayer.

Критерий приёмки: `./gradlew :app-android:assembleDebug` собирается;
превью/скриншот-тесты 4 экранов; импорты только из `shared` (интерфейсы + моки).
Не трогать `catalog` и `engine`.
