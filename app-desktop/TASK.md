# Задача агента 4 — Desktop Linux

Запускать ПОСЛЕ мержа агентов 1–3. Создать модуль `app-desktop`
(Compose Multiplatform Desktop), добавить в `settings.gradle.kts`.

- Точка входа Desktop-приложения, переиспользовать экраны из `ui-common`.
- Player-адаптер на libvlc (vlcj); fallback — внешний процесс mpv.
- Запуск TorrServe-бинарника дочерним процессом (ветка в модуле engine).
- Окно 1920x1080 по умолчанию, стрелки клавиатуры как D-pad.

Критерий приёмки: `./gradlew :app-desktop:packageDeb` собирается; сценарий
Новинки → карточка → диалог кэша → запуск плеера с тестовым streamUrl проходит.
Не трогать `catalog`, `engine`, `ui-common`.
