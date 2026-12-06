# Установка на Steam Deck

Готовый архив можно скачать прямо на Steam Deck:

```sh
mkdir -p /home/deck/Applications
curl -L https://github.com/ebogachev/tv-fix/raw/refs/heads/master/releases/steam-deck/tv-flix-steam-deck-x86_64.tar.gz -o /tmp/tv-flix.tar.gz
tar -xzf /tmp/tv-flix.tar.gz -C /home/deck/Applications
```

Архив также находится в репозитории по пути
`releases/steam-deck/tv-flix-steam-deck-x86_64.tar.gz`.

Архив содержит TV-Flix, Java и TorrServer. Устанавливать JDK и выполнять
`sudo` не нужно. Поддерживается Steam Deck на SteamOS (Linux x86_64).

2. Запуск: `/home/deck/Applications/tv-flix/tv-flix.sh`. Можно запускать двойным
   нажатием в Desktop Mode. Настройки и кэш сохраняются в `~/.cache/tv-flix`.
3. Для запуска из Game Mode откройте Steam в Desktop Mode → **Игры** →
   **Добавить стороннюю игру** → выберите `tv-flix.sh`. После этого TV-Flix
   появится в разделе «Не в Steam».
4. Для воспроизведения нужен VLC или mpv. VLC, установленный через Discover
   (Flatpak), запускается автоматически; `vlc` на `PATH` не требуется. Интернет
   нужен для каталога и стриминга.

В архиве уже есть x86_64 TorrServer; скачивать или настраивать его отдельно не
нужно. Источник по умолчанию — Torrent-Games, он не требует входа.

## Управление с геймпада (Game Mode)

Геймпад Steam Deck работает без настройки Steam Input: приложение читает
виртуальный Xbox-контроллер из `/dev/input/js0`.

- **D-pad / левый стик** — навигация (с автоповтором при удержании).
- **A** — выбрать, **B** — назад, **X** — поиск, **Y** — переключение
  «Фильмы/Сериалы», **LB/RB** — страницы, **Start** — настройки,
  **Select** — домашний экран.
- В плеере: **A** — пауза, **B** — стоп и возврат в приложение,
  **←/→** — перемотка, **↑/↓** — громкость, **Start** — полный экран.
  Команды передаются в окно VLC/mpv через эмуляцию клавиатуры.
- На экране поиска при активном геймпаде появляется экранная клавиатура;
  внизу экрана — подсказки кнопок.

## Сборка архива

На Linux x86_64 из корня проекта:

```sh
./gradlew :app-desktop:packageSteamDeck
```

Результат: `app-desktop/build/steam-deck/tv-flix-steam-deck-x86_64.tar.gz`.
Сборка использует JDK, установленный на компьютере разработчика, но на Steam Deck
JDK не требуется.
