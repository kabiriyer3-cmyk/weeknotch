<p align="center">
  <img src="docs/weeknotch.svg" width="100%" alt="Weeknotch Glass — школьное расписание без интернета для Android 8.0 и новее">
</p>

<p align="center">
  <strong>1.3.5</strong> · <a href="#установка">Установка</a> · <a href="#оформление">Оформление</a> · <a href="#github-actions">GitHub Actions</a> · <a href="#локальная-сборка">Локальная сборка</a> · <a href="CHANGELOG.md">История версий</a>
</p>

# Weeknotch Glass

Сколько осталось до звонка и в какой кабинет идти дальше? Открой **«Сегодня»** или посмотри на виджет. Расписание повторяется каждую неделю, хранится на телефоне и не требует ни аккаунта, ни доступа к интернету.

| Экран | Что на нём можно сделать |
| :--- | :--- |
| **Сегодня** | Посмотреть текущий и следующий урок, кабинет и время до звонка. |
| **Неделя** | Составить расписание с понедельника по пятницу, с 08:00 до 16:00. Перенести урок на другой день и проверить пересечения. |
| **Предметы** | Задать название, кабинет, длительность и цвет один раз. Изменение шаблона не переписывает уже добавленные уроки. |
| **Настройки** | Выбрать язык, включить напоминания, добавить компактный таймер или широкий виджет расписания. |

## Установка

1. В разделе **Releases** открой нужную сборку. В **Assets** выбери файл с расширением `.apk`, а не архив исходников.
2. Открой APK на телефоне с Android 8.0 или новее. Если Android запросит разрешение на установку, выдай его только для доверенного источника.
3. Нажми **«+» → «Добавить урок»**. Если предметов ещё нет, приложение предложит создать первый.

> [!IMPORTANT]
> **Для обновления нужна прежняя подпись.** Если Android не принимает новый APK, не удаляй старую версию, пока не сохранишь данные через **Настройки → Резервная копия → Экспорт расписания**. Сборки с пометкой «тестовая подпись» используют одноразовый ключ.

<details>
<summary>Как перенести данные с другого телефона или из Weeknotch 1.0.0</summary>

Сохрани JSON в прежнем приложении, перенеси файл и выбери **Настройки → Импорт расписания** в Weeknotch Glass. После подтверждения импорт **заменит** текущее расписание и библиотеку предметов. Поддерживаются и старые файлы только с уроками.

У исходного Weeknotch другой пакет (`com.weeknotch.app`). Сначала проверь перенос, потом отключи старые напоминания, чтобы не было дублей. Язык, виджеты и уведомления настраиваются отдельно.

</details>

## Оформление

**В покое** выбранная вкладка отмечена непрозрачной капсулой. Иконки и текст видны без искажений. **При удержании** капсула увеличивается, а стекло работает, пока палец на панели. Отпусти палец или отмени жест — эффект сразу исчезнет, а капсула плавно вернётся к обычному размеру.

Открой **Настройки → Оформление** и задержи палец между вкладками «Неделя» и «Предметы» в предпросмотре. Он работает так же, как нижняя панель, но не переключает разделы приложения.

- **Жидкое стекло** преломляет значки и подписи под пальцем. Сама панель остаётся неподвижной.
- **Матовое стекло** смягчает фон при удержании. В обоих режимах настраиваются прозрачность, преломление и призма.
- **Без стекла** сохраняет расширение капсулы, но отключает оптику и при удержании. Кнопка **«Сбросить оформление»** восстанавливает режим «Жидкое стекло», не меняя расписание.

Заставку **Fold** можно отключить или повторить в разделе **«При запуске»**. Касание или кнопка «Назад» пропускает заставку.

## GitHub Actions

Загрузи **содержимое** архива в корень репозитория, включая скрытую папку `.github`. В корне должны лежать `build.sh` и `src/`. Включи Actions, если они отключены. Запуск вручную: **Actions → Build APK → Run workflow → main** (или `master`).

[Build APK](.github/workflows/build-apk.yml) запускает тесты, собирает APK, проверяет подпись и выравнивание, затем сохраняет APK и файл `.sha256` как артефакт **Weeknotch-Glass-apk**. В релиз попадают те же файлы без повторной сборки.

| Событие | Где искать результат |
| :--- | :--- |
| Push в `main` или `master`, ручной запуск на этих ветках | **Releases** → отдельная сборка с тегом `build-<run_id>` для этого коммита. Ставить тег вручную не нужно. |
| Push тега `v*`, например `v1.3.5` | **Releases** → релиз с этим тегом. |
| Pull request или ручной запуск на другой ветке | Только **Actions → Artifacts**. Без публикации и без постоянного ключа. |

Повторный запуск той же сборки использует тот же тег и заменяет одноимённые файлы. Если тесты или проверка APK не прошли, публикация не запускается. Права `contents: write` нужны только заданию `release`. Оно использует встроенный токен GitHub, отдельный токен добавлять не нужно.

### Подпись релиза

В **Settings → Secrets and variables → Actions → New repository secret** добавь оба секрета:

| Имя | Значение |
| :--- | :--- |
| `WEEKNOTCH_KEYSTORE_BASE64` | Файл `weeknotch.jks` с псевдонимом ключа `weeknotch`, закодированный в Base64 одной строкой. |
| `WEEKNOTCH_KEY_PASSWORD` | Общий пароль хранилища и ключа. |

**С обоими секретами** публикуется обычный релиз. **Без обоих** сборка получает новый временный ключ и публикуется как **Pre-release**. При неполной настройке сборка остановится, чтобы не подменить постоянную подпись. Временный APK не заменит файлы стабильного релиза.

<details>
<summary>Как подготовить Base64 локально</summary>

Linux: `base64 -w0 signing/weeknotch.jks`

PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("signing/weeknotch.jks"))`

Base64 не шифрует ключ. Храни его резервную копию отдельно. Не добавляй в Git ни хранилище, ни его Base64, ни пароль. Ограничь право изменять ветки и теги, из которых выпускаются релизы.

</details>

## Локальная сборка

Linux, Bash 4.4+, JDK 21, Android SDK Command-line Tools, `zip` и `unzip`. Gradle не нужен. Для обновления положи исходный ключ в `signing/weeknotch.jks`, а пароль одной строкой в `signing/key-pass.txt`. Каталог `signing/` исключён из Git.

<details>
<summary>Создать собственный ключ только для новой установки</summary>

```bash
umask 077
mkdir -p signing
# Выполняй только в пустом каталоге signing, чтобы не заменить старую подпись.
if [[ ! -e signing/weeknotch.jks && ! -e signing/key-pass.txt ]]; then
  openssl rand -hex 24 > signing/key-pass.txt
  keytool -genkeypair -noprompt -storetype PKCS12 -alias weeknotch \
    -keystore signing/weeknotch.jks -storepass:file signing/key-pass.txt \
    -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Weeknotch'
fi
```

</details>

Укажи в `ANDROID_HOME` расположение Android SDK, затем из корня проекта выполни:

```bash
sdkmanager --sdk_root="$ANDROID_HOME" 'platforms;android-35' 'build-tools;35.0.1'
export WN_ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
export WN_BUILD_TOOLS="$ANDROID_HOME/build-tools/35.0.1"
bash build.sh
(cd dist && sha256sum -c Weeknotch-1.3.5.apk.sha256)
```

Результат: `dist/Weeknotch-1.3.5.apk`. Если у тебя уже есть `toolchain/android-35/android.jar` и `toolchain/android-15/`, достаточно `bash build.sh`. Номер версии и код обновления задаются в [AndroidManifest.xml](src/main/AndroidManifest.xml). Перед следующим выпуском увеличь `versionCode` и обнови `versionName`.

## Проверки

**Расписание и хранение данных** — для локального прогона нужен тестовый `android-json`. Зависимость не входит в APK.

```bash
mkdir -p build/core_tests
jar=build/core_tests/android-json-test.jar
curl -fsSL -o "$jar" https://repo.maven.apache.org/maven2/com/vaadin/external/google/android-json/0.0.20131108.vaadin1/android-json-0.0.20131108.vaadin1.jar
echo "dfb7bae2f404cfe0b72b4d23944698cb716b7665171812a0a4d0f5926c0fac79  $jar" | sha256sum -c - && sh tests/run-core-tests.sh
```

**Стекло** — при ручном запуске Actions включи `check_glass`. Или запусти [Robolectric](qa/android/README.md) с Maven, JDK и Android SDK локально:

```bash
WN_QA_APIS=32,35 WN_QA_SUITE=com.weeknotch.app.AppearanceFlowTest bash qa/android/run.sh
```

Проверка сравнивает размеры капсулы на четырёх вкладках, проверяет преломление и призму под пальцем, отсутствие двоения и отключение эффекта сразу после отпускания или отмены. На Android 13+ с аппаратным ускорением используется AGSL, на предыдущих версиях и при недоступном шейдере — деформация сетки. Это проверка рендеринга на компьютере, не замер производительности телефона.

---

**Пакет** `com.weeknotch.glass` · **Java** `com.weeknotch.app` · **API** 26–35 (min / target) · [Лицензия иконок Phosphor](src/main/assets/licenses/phosphor-icons.txt)

<details>
<summary>English · Quick start</summary>

Weeknotch Glass is an offline school timetable for Android 8.0+ with English and Russian UI, recurring weekday lessons, widgets, reminders and JSON backups. The selected tab stays solid until pressed. Hold and slide to see the lens, then release to restore the plain indicator. Download the APK from **Releases → Assets**. Back up your timetable before changing signing keys.

Push to `main` or `master`, or run **Actions → Build APK** on either branch. A successful build publishes the APK and SHA-256 file. Version tags use their own release. Set both `WEEKNOTCH_KEYSTORE_BASE64` and `WEEKNOTCH_KEY_PASSWORD` for compatible updates; without them each build is a pre-release with a different key. Pull requests only produce test artifacts.

</details>
