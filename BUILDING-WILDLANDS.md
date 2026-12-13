# Сборка Wildlands APK на своём ПК (Windows)

Собираем мобильный лаунчер локально, без GitHub. GitHub не нужен: аккаунты, модпак и
обновления идут с твоего сервера — как в ПК-лаунчере.

Ветка с кодом Wildlands: **`wildlands`** в репозитории `VoLvaX/PojavLauncher`.

---

## 1. Поставить инструменты (один раз)

Проще всего — **Android Studio** (внутри уже есть JDK, Android SDK и Gradle):
1. Скачай и установи Android Studio: https://developer.android.com/studio
2. При первом запуске он сам докачает Android SDK (нужен **Android 14 / API 34**).
3. В Android Studio: `Tools → SDK Manager → SDK Platforms` → поставь галку **Android API 34**;
   вкладка `SDK Tools` → **Android SDK Build-Tools** и **Android SDK Platform-Tools** (для установки APK по USB).

Если хочешь без Android Studio (только командная строка) — напиши, дам отдельный список.

---

## 2. Скачать код (ветка wildlands)

В папке, где держишь проекты:
```
git clone -b wildlands https://github.com/VoLvaX/PojavLauncher.git Wildlands-APK
cd Wildlands-APK
```
(Если уже клонировал — просто `git checkout wildlands` и `git pull`.)

---

## 3. Положить один внешний файл — LTW

Сборке нужен рендерер LTW (`.aar`). Скачай его сюда — `app_pojavlauncher\libs\ltw-release.aar`:

https://github.com/PojavLauncherTeam/LTW/releases/latest/download/ltw-release.aar

(Просто сохрани файл в папку `app_pojavlauncher\libs\` рядом с остальными `.jar`.)

---

## 4. Сгенерировать список языков

Дважды кликни (или выполни в терминале из корня проекта):
```
scripts\languagelist_updater.bat
```

---

## 5. Собрать APK

**Через командную строку** (из корня проекта):
```
gradlew.bat :app_pojavlauncher:assembleDebug
```
Первая сборка качает зависимости и Gradle — это 5–15 минут. Готовый APK:
```
app_pojavlauncher\build\outputs\apk\debug\app_pojavlauncher-debug.apk
```

**Или через Android Studio:** `File → Open` → выбрать папку проекта → дождаться Gradle sync →
меню `Build → Build App Bundle(s) / APK(s) → Build APK(s)` → по кнопке «locate» найдёшь APK.

---

## 6. Поставить на телефон и проверить вход

1. Перекинь `app_pojavlauncher-debug.apk` на телефон, установи (разреши «неизвестные источники»).
2. Открой — появится экран **Wildlands**, войди своим аккаунтом (это уже работает).

На этом этапе игра ещё не запустится без Java-движка — это следующий шаг (п. 7).

---

## 7. Java-движок (рантайм)

Движок можно не зашивать в APK, а поставить внутри приложения (как у Pojav):
- В приложении: `Настройки → Java → Runtime Manager (Менеджер сред выполнения) → Add/Install`
  и выбрать файл рантайма `.tar.xz`.
- Рантайм (jre21 для 1.21.1) берётся из поддерживаемого репозитория Amethyst — я дам тебе
  прямую ссылку/файл, когда дойдём до запуска игры.

Либо я добавлю шаг, который зашивает движок прямо в APK при сборке — тогда игроку вообще
ничего делать не надо. Решим на следующем шаге.

---

## Что дальше (делаю я, в коде)
- Автоустановка твоей сборки: NeoForge 1.21.1 + 160+ модов с твоего сервера.
- Запуск с authlib и `-Dwildlands.server` — вход сразу на сервер.
- Кнопка ИГРАТЬ = «поставить и запустить Wildlands» вместо ванильного 1.7.10.

Ты правишь только то, что выше (поставить инструменты и собрать). Код я пишу и пушу в ветку
`wildlands`, ты делаешь `git pull` и пересобираешь.
