# TV-Flix для Android TV

## Встроенный TorrServe

APK автономно содержит TorrServe Server MatriX.145 для двух ABI:

- `arm64-v8a`: `src/main/assets/torrserver/torrserver-arm64`, SHA-256 `dea0ca8aafa760bf719411d1980f85101f5be8b60d40d3a83aa53860bbb18dfc`;
- `armeabi-v7a`: `src/main/assets/torrserver/torrserver-arm7`, SHA-256 `361a281e9c7bf12c7c8ec97b6793e9e3cd05a123aa062ce5a263ba514408a809`.

Источник бинарников: https://github.com/YouROK/TorrServer/releases/tag/MatriX.145. При первом запуске движка подходящий файл распаковывается в `files/torrserver/MatriX.145/torrserver`. Для `x86`/`x86_64` встроенного сервера нет: используйте ARM-образ эмулятора или ARM-устройство.

Сервер запускается foreground service с REST API на `127.0.0.1:8090`. Кэш и `torrserver.log` находятся в `cache/torrserver`. Debug APK с обоими ABI занимает около 71 МиБ; размер установленного приложения больше из-за распакованного исполняемого файла и торрент-кэша.

## Сборка и установка

1. Соберите APK из корня репозитория:

   ```bash
   ./gradlew :app-android:assembleDebug
   ```

2. Подключите Android TV или ARM-эмулятор с Android 7.0+ и проверьте подключение:

   ```bash
   adb devices
   ```

3. Установите приложение:

   ```bash
   adb install -r app-android/build/outputs/apk/debug/app-android-debug.apk
   ```

4. На Android 13+ разрешите уведомления, чтобы видеть состояние foreground service:

   ```bash
   adb shell pm grant com.tvflix.android android.permission.POST_NOTIFICATIONS
   ```

5. Запустите TV-Flix:

   ```bash
   adb shell am start -n com.tvflix.android/.MainActivity
   ```

## Проверка на устройстве

1. Откройте каталог и дождитесь реальных раздач Rutor. Проверьте переключение фильмов/сериалов, жанры, пагинацию и поиск с пульта.
2. Откройте раздачу и нажмите «Смотреть». При нескольких видеофайлах выберите нужный файл.
3. Дождитесь заполнения preload-кэша. При первом воспроизведении распаковка сервера может занять дополнительное время.
4. Если установлен VLC, воспроизведение открывается в нём; иначе используется встроенный ExoPlayer.
5. Убедитесь, что видео продолжает играть после перемотки, а кэш не превышает выбранный в настройках размер.
6. Проверьте состояние сервера и журналы:

   ```bash
   adb logcat -s TorrServerService
   adb shell run-as com.tvflix.android ls -l files/torrserver/MatriX.145
   adb shell run-as com.tvflix.android cat cache/torrserver/torrserver.log
   ```

7. Если на устройстве есть `curl`, проверьте REST API:

   ```bash
   adb shell curl -s http://127.0.0.1:8090/echo
   ```

При ошибке запуска проверьте ABI устройства командой `adb shell getprop ro.product.cpu.abi`, доступное место и журнал сервера. On-device проверка требует физического устройства или ARM-эмулятора; JVM-тесты и сборка APK не проверяют запуск нативного бинарника, сетевой доступ к Rutor и воспроизведение на Android.
