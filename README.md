# Weeknotch Glass 1.3.2

Native Android school timetable, English/Russian, Monday–Friday 08:00–16:00 local time. Package: `com.weeknotch.glass`, Java namespace: `com.weeknotch.app`, API 26 minimum / 35 target. No network permissions. Includes schedule storage, optional reminders, compact/wide home-screen widgets, and interactive navigation/switches with AGSL glass on API 33+ and lower-API fallback.

## 1.3.2 · Заставка Fold

Вместо пульсации — сборка исходного знака из трёх контуров. Тонкая грань раскрывается в верхнюю часть логотипа, две нижние складки встают на место с противоположных сторон. Свет за каждой гранью движется вместе с ней. Блик проходит по собранному знаку, затем открывается живой экран приложения. Номинальная длительность — 1,34 с при стандартной скорости анимаций Android. На Android 12+ системный экран показывает первую грань, а не готовую иконку второй раз.

**Настройки → Оформление → При запуске** — выключатель и предпросмотр. Тап или «Назад» пропускает заставку. Из виджета, из напоминаний, после восстановления состояния и при отключённых системных анимациях приложение открывается без дополнительной анимации. Никаких сетевых загрузок, видео или повторов.

Реализация: FoldMotion.java задаёт тайминг, LaunchFold.java рисует оригинальные векторные контуры и две карты света в drawable-nodpi. Независимый тест хореографии включён в tests/run-core-tests.sh. Перед установкой поверх существующего приложения используй прежнюю подпись.

## Панель из 1.3.1

- Нижняя панель стала выше: 68 dp на обычных экранах, 64 или 60 dp на узких. На экране шириной 390 dp сама панель занимает 290 dp, от кнопки «+» её отделяют 12 dp. Размер иконок — 26 dp, подписи подстраиваются под ширину вкладки.
- Линза преломляет фон, а иконки и текст рисуются поверх стекла ровно один раз. Это работает при перетаскивании, в предпросмотре и на старых версиях Android. Если отпустить палец за вертикальной границей панели, прежняя вкладка снова подсвечивается.

## Update from Weeknotch Glass 1.0.1

Build 1.3.2 with the existing signing key to update in place. The package id and schedule storage are unchanged. 1.0.3 fixes legacy mesh row-coordinate deformation. 1.0.4 restores opaque oval switch knobs at rest. 1.0.5 limits dock stretch to actual edge contact/overdrag, without vertical deformation, and refreshes the brand mark. 1.0.6 aligns the nested stadium shapes and matches the live shell and lens during edge stretch. 1.1.0 adds a reusable subject library and interactive weekly planner, retaining the existing timetable on update. 1.2.0 keeps the navigation shell fixed, grows the selected pill while held, removes glints and adds adjustable glass transparency, refraction and subtle chromatic dispersion. 1.2.1 increases the resting pill to a close fit and lets it visibly overflow the fixed dock when held. Settings switches retain the solid white oval at all times and have no state glyphs; appearance controls use matching iOS-style sliders. The new planner presents a compact day list and supports multi-day assignment, exact wheel time selection, and stable automatically assigned subject colors. 1.2.2 unifies the vector navigation and planner icons, rounds the dock shoulders, makes the resting rail opaque, and adds a wider elastic optical lens with a directional rebound. 1.2.3 matches the reference proportions more closely: a 50–52dp opaque rail, 4dp resting lens inset, truly circular end caps, no idle contour strokes, adaptive centered width, and unobtrusive edge optics during lift. 1.2.4 unifies the subject library and planner with compact flat rows and circular subject pictograms, and replaces app-owned stock dialogs and transient Toast messages with themed dialogs and banners. System permission, document picker and scheduled reminder notifications remain native. 1.2.5 makes the Subjects tab a pure library with add/edit actions and introduces a rounded dock-only vector icon family; planning remains available from Week and the global add control. 1.2.6 applies the common neutral grayscale palette and rounded semantic glyphs to planner, sheets, forms, time wheels and in-app banners; preserves subject accent colors. 1.2.7 replaces simple selection sheets with anchored context menus for language, global Add, widgets and lesson day; full forms and confirmations remain dialogs. 1.2.8 adds speed-sensitive terminal collision squash, asymmetric follow-through and underdamped lens motion; the Quick Add menu morphs from its anchored button into one continuous silhouette. Page, planner and dialog transitions are short and honor reduced-motion settings. 1.3.0 makes the interface self-explanatory: the dock labels every tab; Today and Week show one labelled Edit button instead of two bare glyphs; + offers Add lesson directly (creating a first subject when needed); Week has a single weekday picker with per-day lesson dots, a highlighted today, a This week shortcut and a full day card with times, breaks, rooms and Add lesson; Today names weekends, early mornings and tomorrow's first lesson, shows the next room and offers a three-step setup on first launch; Settings are grouped into Timetable, Reminders, Display and Backup, and the fixed school hours no longer look editable; Subjects show how often each subject is placed and use a labelled Add button; the planner explains drag-to-move. A GitHub Actions workflow builds and signs the APK.

## Appearance

Open Settings → Appearance to switch between Liquid Glass, Frosted and Solid. Transparency, refraction and prism strength can be adjusted independently for the moving selection lens; the rail and plus control remain opaque; the preferences apply immediately and persist across restarts. Reset restores the default glass preset.

## Subjects and planning

On the Subjects tab, add a reusable subject with title, optional room, length, and color. The initial color is selected automatically and may be changed. Choose Plan week, select a weekday and use Add lesson to choose a subject. The planner suggests an available time, shows breaks, and supports multi-day placement with all-or-none conflict checking. Use the two-column hours/minutes wheel for arbitrary minute precision. Tap an existing row to edit, move or delete it. Placed lessons repeat weekly; existing occurrences can be edited independently. Editing/deleting a template does not alter already scheduled lessons, and clashes are rejected. The Today Day flow ribbon scrubs the actual daily schedule without editing it.

Existing Weeknotch Glass timetables automatically seed the new subject library. Export schedule saves subjects and lesson occurrences; existing v1 exports can still be imported. Import explicitly replaces both lists after confirmation.

## Migration from original Weeknotch 1.0.0

The old app used `com.weeknotch.app` and a different signing key. Keep it installed and export its timetable JSON using Settings → Export schedule. Open Weeknotch Glass → Import schedule, select the JSON, and confirm. Only schedule transfers; language/reminders and home-screen widgets are configured independently. Disable alarms in the old app after confirming the new data so notifications do not duplicate. No old data is read automatically.

## Build

Use Android SDK Platform 35 revision 2 and Android SDK Build-Tools 35.0.1. The files are available from Google's Android repository:

- `https://dl.google.com/android/repository/platform-35_r02.zip` SHA-1 `0bb560a90a7a2cbd0dd8348224d518b638fe7949`. Unzip into `toolchain/` to obtain `android-35/android.jar`.
- `https://dl.google.com/android/repository/build-tools_r35.0.1_linux.zip` SHA-1 `e009a9b188cfeb1d2b4c318ab5cb4f1ddc368861`. Unzip into `toolchain/` to obtain `android-15/` (Android's archive uses that folder name).

A Java 21 JDK (or runtime with `jdk.compiler` module), Python 3 for optional QA, `zip`, `unzip` and Linux environment required. Run `bash build.sh`. It compiles resources, compiles Java against the Android API, dexes, aligns, signs and verifies.

**Signing:** Keep the private backup `Weeknotch_PRIVATE_signing_backup.zip` separate from this source archive. Restore the original key locally to `signing/` if building compatible updates. The source archive deliberately excludes all private signing material and build intermediates. For an independent local build, generate your own Android signing keystore with alias `weeknotch`, place it at `signing/weeknotch.jks`, and provide its matching store/key password in `signing/key-pass.txt` (keep that file private). An independently signed APK cannot update an installation signed by the original key. Never publish private signing keys.

## Tests

`sh tests/run-core-tests.sh` exercises schedule engine and storage with host doubles. `qa/liquid_lens_smoke.py` requires Python `skia-python` and exercises the exact shader via raster pixel readback. Host-JVM qa/LiquidMeshSmoke.java checks the exact forward mesh used on older Android versions. The widget timer models are tested in tests/WidgetChecks.java. These tests are not a physical Android device run.

## Build with GitHub Actions

`.github/workflows/build-apk.yml` builds the APK on GitHub with the same `build.sh`: it downloads Android SDK Platform 35 r2 and Build-Tools 35.0.1 from Google (SHA-1 checked), runs the core tests, builds, signs and uploads `Weeknotch-1.3.2.apk` as the workflow artifact **Weeknotch-Glass-apk**. It runs on pushes to `main`/`master`, on pull requests and by hand (Actions → Build APK → Run workflow). Pushing a `v*` tag also attaches the APK to a GitHub Release.

Without secrets the workflow signs with a throwaway key: the APK installs, but cannot update an installation signed with your key. For compatible updates add two repository secrets (Settings → Secrets and variables → Actions):

- `WEEKNOTCH_KEYSTORE_BASE64`: your `weeknotch.jks` as one base64 line (`base64 -w0 weeknotch.jks`, or in PowerShell `[Convert]::ToBase64String([IO.File]::ReadAllBytes("weeknotch.jks"))`);
- `WEEKNOTCH_KEY_PASSWORD`: its store/key password.

## Сборка APK через GitHub Actions

1. Создай репозиторий на GitHub и загрузи в него содержимое архива вместе со скрытой папкой `.github`.
2. Открой вкладку **Actions** → **Build APK** → **Run workflow**. Сборка также запускается при каждом push в `main`/`master`.
3. Когда сборка завершится, скачай артефакт **Weeknotch-Glass-apk** внизу страницы запуска: внутри лежит `Weeknotch-1.3.2.apk`.

Без секретов APK подписывается временным ключом: он установится, но не обновит приложение, подписанное твоим ключом (старую версию придётся удалить, поэтому сначала сделай экспорт расписания). Чтобы обновлять установленное приложение, добавь в **Settings → Secrets and variables → Actions** два секрета:

- `WEEKNOTCH_KEYSTORE_BASE64`: файл `weeknotch.jks` в base64 одной строкой (`base64 -w0 weeknotch.jks` или в PowerShell `[Convert]::ToBase64String([IO.File]::ReadAllBytes("weeknotch.jks"))`);
- `WEEKNOTCH_KEY_PASSWORD`: пароль от него.

При push тега вида `v1.3.2` APK автоматически прикрепляется к GitHub Release.

## Что нового в 1.3.0

- Под каждой иконкой нижней панели есть подпись: «Сегодня», «Неделя», «Предметы», «Настройки».
- Вместо двух безымянных значков в заголовке — одна кнопка «Изменить» с текстом.
- Кнопка «+» сразу предлагает «Добавить урок»; если предметов ещё нет, сначала создаётся предмет, а затем он ставится в расписание.
- «Неделя»: один переключатель дней с точками-индикаторами количества уроков и подсветкой сегодняшнего дня, подпись «Эта неделя / Следующая неделя», кнопка «Текущая» для возврата и карточка дня с временем, переменами, кабинетами и строкой «Добавить урок».
- «Сегодня»: понятные статусы (выходные, уроки ещё не начались, сегодня нет уроков), «Завтра» для следующего урока, кабинет следующего урока, стрелки у уроков, ссылка «Добавить урок на сегодня» и пошаговое руководство при первом запуске.
- «Настройки» разбиты на разделы «Расписание», «Напоминания», «Отображение», «Резервная копия»; фиксированные школьные часы больше не выглядят как изменяемая настройка.
- «Предметы»: кнопка «Добавить» с подписью, карандаш вместо «трёх точек», у каждого предмета видно, сколько раз в неделю он стоит в расписании; понятное пустое состояние.
- Редактор расписания подсказывает, что урок можно перетащить на другой день; кнопка «Авто» стала «Подобрать».
