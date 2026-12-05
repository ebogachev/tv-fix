# Установка на Steam Deck

Готовый архив содержит TV-Flix, Java и TorrServer. Устанавливать JDK и выполнять
`sudo` не нужно. Поддерживается Steam Deck на SteamOS (Linux x86_64).

1. Скопируйте `tv-flix-steam-deck-x86_64.tar.gz` на Steam Deck и распакуйте его,
   например в `/home/deck/Applications`. Через Konsole:

   ```sh
   mkdir -p /home/deck/Applications
   tar -xzf tv-flix-steam-deck-x86_64.tar.gz -C /home/deck/Applications
   ```

2. Запуск: `/home/deck/Applications/tv-flix/tv-flix.sh`. Можно запускать двойным
   нажатием в Desktop Mode. Настройки и кэш сохраняются в `~/.cache/tv-flix`.
3. Для запуска из Game Mode откройте Steam в Desktop Mode → **Игры** →
   **Добавить стороннюю игру** → выберите `tv-flix.sh`. После этого TV-Flix
   появится в разделе «Не в Steam».
4. Для воспроизведения нужен VLC или mpv, доступный на `PATH`. Установите VLC
   через Discover, если его ещё нет. Интернет нужен для каталога и стриминга.

В архиве уже есть x86_64 TorrServer; скачивать или настраивать его отдельно не
нужно. Источник по умолчанию — Torrent-Games, он не требует входа.

## Сборка архива

На Linux x86_64 из корня проекта:

```sh
./gradlew :app-desktop:packageSteamDeck
```

Результат: `app-desktop/build/steam-deck/tv-flix-steam-deck-x86_64.tar.gz`.
Сборка использует JDK, установленный на компьютере разработчика, но на Steam Deck
JDK не требуется.
