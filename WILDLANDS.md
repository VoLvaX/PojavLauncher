# Wildlands Mobile Launcher

Форк PojavLauncher (v3_openjdk, OpenJDK 21) под сервер **Wildlands** (Minecraft 1.21.1 NeoForge).
Цель: мобильный лаунчер с паритетом к ПК-версии — вход через аккаунты Wildlands,
автоматическая установка полной сборки модов, авто-подключение к серверу.

Лицензия: PojavLauncher — **GPLv3**. Форк остаётся GPLv3, исходники открыты.
Ключи сервера Wildlands (admin.key, приватные RSA/Ed25519) в приложение **не попадают**.

## Что уже сделано
- Ветка `wildlands`.
- Модуль протокола: `net.wildlands.mobile.WildlandsClient` + `Json` — чистая Java
  (HttpURLConnection + javax.crypto, без java.net.http ради совместимости со старыми Android).
  Умеет: register / login / me / play / проверку подписи сборки (Ed25519) / загрузку файлов сборки.
  Протестирован против живого плагина (8/8).

## План интеграции (точки в коде Pojav)
1. **authlib-injector** — в Pojav его нет. Положить `authlib-injector.jar` в assets,
   при запуске добавлять `-javaagent:<path>=<authUrl>` в JVM-аргументы
   (`Tools.getMinecraftJVMArgs` / сборка `javaArgList`). Аккаунт Wildlands → userType msa.
2. **Аккаунт** — переиспользовать `value/MinecraftAccount` (accessToken, profileId=UUID, username),
   добавить признак аккаунта Wildlands + хранить authUrl.
3. **Экран входа** — фрагмент на `WildlandsClient`, прячем Microsoft/local вход.
4. **Установщик сборки** — см. «Этап B» ниже.
5. **Брендинг** — имя, иконка, applicationId (`net.kdt.pojavlaunch` → отдельный для Wildlands).

## Статус
- Этап A готов и проверен на телефоне: вход Wildlands работает (аккаунт создаётся/выбирается),
  приложение ставится и открывается. Ошибка `Failed to autopick runtime` — нет рантайма (ожидаемо).
- CI: свой workflow `.github/workflows/wildlands.yml` собирает APK (android.yml на этой ветке отключён).

## Сборка (CI)
`.github/workflows/wildlands.yml`: checkout → JDK21 → LTW (GitHub Releases) →
рантаймы Java 8/17/21 через nightly.link (публично, без логина) в `assets/components/{jre,jre-new,jre-21}` →
`gradle :jre_lwjgl3glfw:build` (JDK21) → `assembleDebug` (JDK17) → артефакт `wildlands-apk`.
Старый `android.yml` падал: `apt` без sudo в Get LTW + authed cross-repo JRE из upstream (могли истечь).

## Этап B — установщик сборки (ключевые факты из разбора Pojav и ПК-лаунчера)
- Папки Pojav = стандартный `.minecraft` (`DIR_GAME_NEW`): `versions/<id>/<id>.{json,jar}`, `libraries/`, `assets/`, `<gameDir>/mods/`.
- Pojav **сам** качает ваниль+ассеты+библиотеки: `MinecraftDownloader` обрабатывает `inheritsFrom`
  (рекурсивно качает родительскую ваниль). Значит свой выкачиватель ассетов не нужен.
- Этот форк Pojav **не умеет NeoForge**. ПК-лаунчер ставит NeoForge, **запуская установщик**:
  `java -jar neoforge-<v>-installer.jar --install-client <dir>` (game.js:758) — процессоры патчат MC.
- Пак сервера (`WildlandsClient.pack`, подпись Ed25519) содержит: установщик NeoForge + `install_profile.json` + `version.json`
  как `libraries/...`, моды `mods/...`, конфиги. Файлы по `/wl/pack/files/<sha1>`.
- План мобильного установщика:
  1. Поставить ваниль 1.21.1 через Pojav (`MinecraftDownloader`).
  2. Скачать файлы пака (`pack.files`) в `DIR_GAME_NEW/<path>` (проверка sha1).
  3. Запустить установщик NeoForge headless через встроенный рантайм (у Pojav есть запуск .jar).
  4. Профиль Wildlands: `lastVersionId=neoforge-1.21.1`, `gameDir`, `javaArgs` = authlib + `-Dwildlands.server`.
  5. Запуск Pojav'ом.
- Запуск с authlib (как на ПК, game.js:1025): `-javaagent:<authlib>=<authUrl>` +
  `-Dauthlibinjector.yggdrasil.prefetched=<base64(GET authUrl/)>`; аккаунт Wildlands → userType msa.
  Точка вставки — `Tools.launchMinecraft`, аргумент доступен как `minecraftAccount`.
- Ed25519 на Android: JCA `Signature("Ed25519")` требует API 33+ — для API<33 нужен свой проверяльщик подписи.
