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
4. **Установщик сборки** — скачать подписанную сборку в игровую папку профиля Pojav,
   прописать профилю JVM-флаги и `-Dwildlands.server`.
5. **Брендинг** — имя, иконка, applicationId (`net.kdt.pojavlaunch` → отдельный для Wildlands).

## Сборка (CI)
`.github/workflows/android.yml` собирает debug APK и кладёт в артефакт `app-debug`.
Ключ CurseForge необязателен (подставляется заглушка). Шаги gplay/aab пропускаются на форке.
Риск: JRE тянутся артефактами из upstream (PojavLauncherTeam) — могли истечь (проект закрыт);
если так — адаптируем workflow.
