# Как получить APK

## Вариант 1. GitHub Actions (без установки Android Studio)
1. Создайте аккаунт на github.com и новый репозиторий (Private подойдёт).
2. Загрузите в него **всё содержимое** папки проекта (Add file → Upload files; важно, чтобы папка `.github/workflows` тоже попала в репозиторий).
3. Откройте вкладку **Actions → Build SCGO APK → Run workflow** (или сборка стартует сама после загрузки).
4. Через 5–10 минут: справа на главной странице репозитория появится **Releases → SCGO build N** с прямыми ссылками `SCGO-debug.apk` и `SCGO-release.apk` (их можно открыть прямо с телефона). Те же файлы лежат в Actions → запуск → Artifacts.
5. Установите любой из них.
   (release подписан debug-ключом — для личной установки достаточно.)

Если сборка упала — откройте лог шага «Build Debug + Release APK» и пришлите мне ошибку.

## Вариант 2. Android Studio
1. Установите Android Studio (Koala или новее), откройте папку проекта.
2. Дождитесь Gradle Sync.
3. Build → Build APK(s). Файл: `app/build/outputs/apk/debug/app-debug.apk`.

## Вариант 3. Командная строка (JDK 17 + Android SDK)
```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
```

## Установка на телефон
Скопируйте APK на телефон, откройте его и разрешите установку из неизвестных источников.
