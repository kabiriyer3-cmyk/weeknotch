# Weeknotch Glass · История изменений

## 1.3.5 · Компактная панель и стекло при удержании

- В покое значки и подписи не преломляются. Стекло включается при касании и перетаскивании, отключается сразу при отпускании или отмене. Предпросмотр ведёт себя так же.
- Панель стала уже по горизонтали. На экране 390 dp ширина четырёх вкладок уменьшилась с 290 до 270 dp, обычной капсулы — примерно с 70 до 65 dp. При удержании размер прежний: около 86 × 76 dp.
- У всех четырёх вкладок одинаковые пропорции капсулы. Отдельная кнопка «+» и высота панели не изменились. Код обновления — 23.

## 1.3.4 · Liquid Glass из 1.3.0

- Линза снова преломляет настоящие значки и подписи вкладок, а не снимок расписания. Убран дополнительный градиент из 1.3.3.
- Внутри движущейся капсулы видна только преломлённая часть вкладки. Обычная отрисовка продолжается снаружи по той же границе.
- Сохранены увеличенная панель, адаптивные подписи, отмена жеста, предпросмотр, заставка Fold и публикация APK. Код обновления — 22.

## 1.3.3 · Капсула и автоматические релизы

- Исправлено преломление внутри выбранной вкладки и в предпросмотре. Непрозрачный фон панели больше не перекрывает снимок страницы для линзы. Подписи и значки рисуются отдельно.
- Добавлена проверка неподвижной линзы на контрастных фонах для API 32 и 35.
- Сборки основной ветки публикуют APK и SHA-256 в Releases без ручного тега. Тестовая подпись помечается как Pre-release.
- Номер версии для APK берётся из манифеста, код обновления — 21.

## 1.3.2 · Заставка Fold

Вместо пульсации — сборка исходного знака из трёх контуров. Тонкая грань раскрывается в верхнюю часть логотипа, две нижние складки встают на место с противоположных сторон. Свет за каждой гранью движется вместе с ней. Блик проходит по собранному знаку, затем открывается живой экран приложения. Номинальная длительность — 1,34 с при стандартной скорости анимаций Android. На Android 12+ системный экран показывает первую грань, а не готовую иконку второй раз.

**Настройки → Оформление → При запуске** — выключатель и предпросмотр. Тап или «Назад» пропускает заставку. Из виджета, из напоминаний, после восстановления состояния и при отключённых системных анимациях приложение открывается без дополнительной анимации. Никаких сетевых загрузок, видео или повторов.

Реализация: FoldMotion.java задаёт тайминг, LaunchFold.java рисует оригинальные векторные контуры и две карты света в drawable-nodpi. Независимый тест хореографии включён в tests/run-core-tests.sh. Перед установкой поверх существующего приложения используй прежнюю подпись.

## 1.3.1 · Панель навигации

- Нижняя панель стала выше: 68 dp на обычных экранах, 64 или 60 dp на узких. На экране шириной 390 dp сама панель занимает 290 dp, от кнопки «+» её отделяют 12 dp. Размер иконок — 26 dp, подписи подстраиваются под ширину вкладки.
- Линза преломляет фон, а иконки и текст рисуются поверх стекла ровно один раз. Это работает при перетаскивании, в предпросмотре и на старых версиях Android. Если отпустить палец за вертикальной границей панели, прежняя вкладка снова подсвечивается.

## 1.3.0 · Навигация и планирование

- Под каждой иконкой нижней панели есть подпись: «Сегодня», «Неделя», «Предметы», «Настройки».
- Вместо двух безымянных значков в заголовке — одна кнопка «Изменить» с текстом.
- Кнопка «+» сразу предлагает «Добавить урок»; если предметов ещё нет, сначала создаётся предмет, а затем он ставится в расписание.
- «Неделя»: один переключатель дней с точками-индикаторами количества уроков и подсветкой сегодняшнего дня, подпись «Эта неделя / Следующая неделя», кнопка «Текущая» для возврата и карточка дня с временем, переменами, кабинетами и строкой «Добавить урок».
- «Сегодня»: понятные статусы (выходные, уроки ещё не начались, сегодня нет уроков), «Завтра» для следующего урока, кабинет следующего урока, стрелки у уроков, ссылка «Добавить урок на сегодня» и пошаговое руководство при первом запуске.
- «Настройки» разбиты на разделы «Расписание», «Напоминания», «Отображение», «Резервная копия»; фиксированные школьные часы больше не выглядят как изменяемая настройка.
- «Предметы»: кнопка «Добавить» с подписью, карандаш вместо «трёх точек», у каждого предмета видно, сколько раз в неделю он стоит в расписании; понятное пустое состояние.
- Редактор расписания подсказывает, что урок можно перетащить на другой день; кнопка «Авто» стала «Подобрать».

## Previous releases

- **1.2.8** · Adds speed-sensitive terminal collision squash, asymmetric follow-through and underdamped lens motion; the Quick Add menu morphs from its anchored button into one continuous silhouette. Page, planner and dialog transitions are short and honor reduced-motion settings.
- **1.2.7** · Replaces simple selection sheets with anchored context menus for language, global Add, widgets and lesson day; full forms and confirmations remain dialogs.
- **1.2.6** · Applies the common neutral grayscale palette and rounded semantic glyphs to planner, sheets, forms, time wheels and in-app banners; preserves subject accent colors.
- **1.2.5** · Makes the Subjects tab a pure library with add/edit actions and introduces a rounded dock-only vector icon family; planning remains available from Week and the global add control.
- **1.2.4** · Unifies the subject library and planner with compact flat rows and circular subject pictograms, and replaces app-owned stock dialogs and transient Toast messages with themed dialogs and banners. System permission, document picker and scheduled reminder notifications remain native.
- **1.2.3** · Matches the reference proportions more closely: a 50–52dp opaque rail, 4dp resting lens inset, truly circular end caps, no idle contour strokes, adaptive centered width, and unobtrusive edge optics during lift.
- **1.2.2** · Unifies the vector navigation and planner icons, rounds the dock shoulders, makes the resting rail opaque, and adds a wider elastic optical lens with a directional rebound.
- **1.2.1** · Increases the resting pill to a close fit and lets it visibly overflow the fixed dock when held. Settings switches retain the solid white oval at all times and have no state glyphs; appearance controls use matching iOS-style sliders. The new planner presents a compact day list and supports multi-day assignment, exact wheel time selection, and stable automatically assigned subject colors.
- **1.2.0** · Keeps the navigation shell fixed, grows the selected pill while held, removes glints and adds adjustable glass transparency, refraction and subtle chromatic dispersion.
- **1.1.0** · Adds a reusable subject library and interactive weekly planner, retaining the existing timetable on update.
- **1.0.6** · Aligns the nested stadium shapes and matches the live shell and lens during edge stretch.
- **1.0.5** · Limits dock stretch to actual edge contact/overdrag, without vertical deformation, and refreshes the brand mark.
- **1.0.4** · Restores opaque oval switch knobs at rest.
- **1.0.3** · Fixes legacy mesh row-coordinate deformation.
