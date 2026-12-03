# KochBrowser 0.6.0

Экспериментальный Android-браузер на Kotlin, Jetpack Compose, Material 3 и Mozilla GeckoView. Независимая реализация, без копирования исходников Cat Browser (у него не заявлена лицензия на собственный код). Логотип предоставлен пользователем и выровнен в квадрат.

## Реализовано в исходниках
- Домашняя страница, поиск и адресная строка сверху или снизу.
- Вкладки (до 16), отдельные приватные сессии, история и закладки.
- GeckoRuntime создаётся лениво, фоновые сессии деактивируются; при нехватке памяти или вручную закрываются фоновые сессии, URL остаются. При повторном открытии страницы загружаются заново, состояние формы и навигации не восстанавливается.
- Google, DuckDuckGo, Brave Search; тёмная, светлая и динамическая системная тема.
- Настройка GeckoView Tracking Protection, без собственной аналитики.
- ARM64, package `dev.w0rd3r.kochbrowser`, minSdk 26 (фактическая совместимость зависит от GeckoView и библиотек), targetSdk 36.

## Сборка
В архиве нет Gradle Wrapper JAR и Android SDK. Используйте Gradle 9.6.0 и JDK 17; Android SDK Platform 37.2, Build Tools 37.0.0. В Android Studio можно открыть корень проекта, выбрать указанную установленную версию Gradle и выполнить Gradle Sync.

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

APK ожидается в `app/build/outputs/apk/debug/`.

### GitHub Actions
Создайте новый репозиторий, загрузите **содержимое** архива (включая скрытый каталог `.github`) в корень ветки main. Workflow `KochBrowser Android` автоматически попытается выполнить тесты и сборку при push в main; также доступен Run workflow. После успешной сборки скачайте артефакт `KochBrowser-0.6-arm64-debug`. Это отладочная подпись; для обновлений без переустановки необходимо один раз создать собственный release keystore, хранить его вне репозитория и использовать при каждой релизной сборке. Не публикуйте приватные ключи и пароли.

## Статус
Полная сборка и проверка на устройстве не выполнялись: в среде создания нет Android SDK, Gradle и сети для загрузки зависимостей. Это исходный проект, не готовый APK. Интеграции расширений, загрузок, файловых диалогов, разрешений сайтов, синхронизации, полноценного восстановления сессий и обновлений движка предстоит реализовать и протестировать. Попапы/новые окна сайтов пока не обслуживаются. Приватный режим не делает пользователя анонимным в сети. Не используйте непроверенную сборку для чувствительных данных. Скорость, расход памяти и размер необходимо измерять на физическом устройстве.

## Компоненты
Mozilla GeckoView — MPL 2.0 (https://www.mozilla.org/MPL/2.0/); AndroidX и Jetpack Compose — Apache 2.0. При распространении APK необходимо выполнить требования лицензий включённых библиотек, включая уведомления и доступ к соответствующим исходникам GeckoView. Версия GeckoView зафиксирована на 161.0.20261118180411; перед публичным релизом проверяйте обновления безопасности.

## UI 0.2
Компактная адресная строка, четыре быстрых ссылки в ряд, локальные стилизованные векторные логотипы, иконки навигации и статус защиты от трекеров (не счётчик). Новых сетевых запросов для значков нет.

## UI 0.3
Локальные SVG из SuperTinyIcons (MIT, см. assets/licenses), AndroidSVG 1.4 (Apache 2.0). Настройки оформления с предпросмотром, акцентом HEX, фонами, размером и формой ярлыков, количеством столбцов, скрытием элементов и отдельных ярлыков, расположением панелей. Изменения сохраняются в SharedPreferences.

## UI 0.4
Real site icons are fetched at build time as PNG/ICO/WebP and packed as PNG; see scripts/fetch_site_icons.py and generated site-icons/sources.json. If an icon cannot be downloaded, a generic globe is shown. No icon service requests at runtime. For a local build run `python3 -m pip install Pillow==11.3.0` and `python3 scripts/fetch_site_icons.py` before Gradle. Adds custom shortcuts, ordering, local wallpaper, tab filtering and reopening, share page, and a configurable warm session budget. Tabs restore URL only after unloading. Brand names and assets remain the property of their respective owners.

## UI 0.5 — Анимации
Spring press feedback, staged homepage entry, animated tab counter, focus and progress, animated list changes and live appearance preview. Configurable Smooth / Expressive / Off motion. GeckoView itself remains a single native view (no concurrent animated copies of sessions). System duration scale is respected by Compose animations. On-device visual performance is not yet measured.

## UI 0.6
Separate settings categories, explanatory labels and previews. Removed cascading per-item entry effects, excessive button scaling, address field scaling and loading-bar layout shifts. GeckoView and icon pipeline unchanged.
