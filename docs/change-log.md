# Change Log — INPX Book Reader MEEBOOK M7

## 2026-11-27 — 1.14.1 (merge upstream + 3 замечания по UI читалки)

**Merge:** `upstream/master` (v1.14.1, 20 коммитов) в `feature/meebook-m7`.
Конфликты были только в `public/inpx-reader/index.{en,}.html` — собранная
генерация; решили перегенерацией `scripts/generate-reader-html.mjs`
(версия ассетов → `95d243a44d3d`). Генератор сохранил M7-хром (Wi-Fi tile,
автолист, E-Ink tile, font chip, line-height stepper, M7 e-ink group) и
upstream-изменения (fontSize до 48, дефолты статус-бара) одновременно.
`tsc --noEmit` — чисто.

**П.1 — заливка иконки батареи по центру вместо слева.** `renderBattery()`
(в `reader.js`) центрировал внутреннюю заливку: `x = 3 + (26 - w)/2`.
Убрано — заливка растёт от левого края (`x` фиксирован `3`, ширина по
процентам). Иконка батареи теперь «наполняется слева», как штатная.

**П.2 — нижняя рамка MEEBOOK = аппаратный «Назад», закрывала книгу и уводила
на главную; добавлено отключение в настройках (по умолчанию отключено).**
Проверено `getevent`: нажатие на нижнюю рамку (где надпись MEEBOOK)
генерирует `KEY_BACK` (устройство gpio-keys), а не отдельный OEM-код.
Поток: native → Capacitor `backButton` → `FoliateReader.useBackHandler` →
`postMessage('inpx-reader-back')` → `bootstrap.handleAppBack` →
`__READER_HANDLE_BACK__` → (ничего осталось не свернуть) → `closeReader()` →
главная. Как в Haoqing (там `ReaderActivity.toBack` / `moveTaskToBack`) —
это штатное поведение «Назад». Решение: новая настройка читалки
`m7BezelBackToHome` (по умолчанию `false`). В `__READER_HANDLE_BACK__`
добавлен guard: **только на M7** (`m7EinkAvailable` — нативный `getM7EinkSettings.supported`,
true лишь на rk356x/Haoqing/MEEBOOK) и пока опция не включена — финальный
системный «Назад» (ничего не осталось свернуть) игнорируется, остаёмся в
книге. На не-M7 устройствах `m7EinkAvailable=false` → guard не срабатывает,
«Назад» закрывает книгу как раньше (без регрессии). Toolbar ← (fromToolbar)
и включённый режим уходят «на главную» всегда. UI: чекбокс
`Кнопка «Назад» на нижней рамке (MEEBOOK)` в Настройки → Управление
(`rs-m7-bezel-back-group`), виден только на M7 (синхронизируется вместе с
`rs-m7-eink-group` по `m7EinkAvailable`).

**П.3 — «стиль иного вида» в тексте (FB2 `<code>` = emphasis).** На странице с
абзацами вроде «У нас в гостях твой папа…» такие фрагменты в EPUB обёрнуты
в `<code>` (FB2-конвенция «emphasis»: мысли/цитаты/чужие строки).
Стыковая вёрстка делает `code { font-family: monospace; font-size: 70% }`,
а ридер дополнительно форсил `pre, code, kbd, samp { font-family: mono }`
(в `getBookCSS()`). Итого: моноширинный меньший шрифт — читается чужеродно.
Правка в `getBookCSS()`: `code, kbd, samp { font-family: inherit !important;
font-size: inherit !important; font-style: italic }` — теперь этот «акцент»
берёт шрифт основного текста, тот же размер, только наклонный; настоящие
блоки `pre` (кода) остаются моноширинными.

**Изменённые файлы:** `public/inpx-reader/reader.js` (П.1, П.2 guard +
default + bind + sync, П.3), `scripts/generate-reader-html.mjs` (П.2 чекбокс
в HTML), `public/inpx-reader/reader-i18n-{ru,en}.json` (П.2 строки),
`public/inpx-reader/index{,.en}.html` (пересобрано генератором).
Плюс: `public/foliate/footnotes.js` — восстановление фикса fbc-сносок
(d317641, 2 строки `link-footnote`), который `build:app` перетёр из
`inpx-library-server` (`sync-foliate-assets.mjs` копирует foliate-движок
из сервера, где фикса нет). **Следствие:** APK, собранные 2026-11-27,
без этого фикса; в сервере фикс пока не добавлен — следующая сборка
перетрёт его снова. Лечится либо фиксом в `inpx-library-server/public/
foliate/footnotes.js`, либо повторным patch в sync-скрипте (решение —
после согласования). И `package.json` (`allowScripts: esbuild`) — npm v10
иначе блокирует postinstall esbuild при `npm ci`.

**Проверка:** все 3 правки подтверждены в пакете APK (`unzip -p .../reader.js`,
`.../index.html`): guard `m7EinkAvailable && !S.m7BezelBackToHome`, батарея
`x='3'`, `code,kbd,samp{font-family:inherit…}`, `rs-m7-bezel-back-group`
(оба языка). `npm run build:android` — BUILD SUCCESSFUL. Установка UI-поведений
(батарея, рамка, наклонный шрифт) — на устройстве пользователем.

**APK:** `builds/debug/inpx-book-reader-m7-v26-1.14.1-3fixes.apk`,
SHA-256 `6f055d69bced0c34ebbe7923dbacbd84d2e0214c85ab4156637582ab4142e11f`,
versionCode 26 / versionName 1.14.1, собран на JDK 21 (Gradle 9.7.1 требует
JDK 21, не 17 — см. м7-build-environment).

## 2026-11-09 — R1.13.0-m7.9 (круг 2 замечаний + плитка Wi‑Fi в меню читалки)

**Замечания пользователя (5) + новая задача (Wi‑Fi-плитка).**

**П.1 — «R» и «256» в строке состояния → меню.** Это QS-плитки M7:
- **R** = A2-режим перерисовки e-ink (быстрая анимированная, `EPD_A2=12`,
  выкл = 7/PART_GC16);
- **256** = гамма-режим 256 оттенков серого (`persist.hq.gray256=256`).
Глобальные свойства пишут только uid system — иконки в строке состояния из
обычного приложения не переключаются. Доступный эквивалент — **per-app**:
SystemUI выставляет exported-провайдер `content://com.android.systemui.eink`
(класс `EinkSettingsProvider`, без проверок прав), и framework при фокусе окна
применяет наш ряд к панели (`Activity.haoqingCustomOther → autoUpdateMode` →
`HqAdditionManager.setSysProp sys.hq.updatemode` + полный кадр). Новый
`M7EinkSettings.java` зеркалит записи SystemUI-плиток для сторонних
приложений (`PaintConf.setAutoA2Enabled`/`setColor256Enabled`): A2 →
`{is_refresh_setting:1, refresh_mode:"12"}`, 256 → `refresh_mode:"256"`, выкл →
`{is_refresh_setting:0}` (row нет — вставляется полный ряд по умолчанию).
В ридере: группа «Режим перерисовки (M7)» в Настройки → Управление
(`rs-m7-eink-group`, seg off/A2/256), метод `setM7EinkMode` + `getM7EinkSettings`
в bridge. **A2 подтверждено live** (logcat: `setSysProp`/`sendOneFullFrame`
после записи ряда 12). 256 per-app записывается, но framework не
переопределяет `sys.hq.updatemode` на "256" для сторонних (это sentinel) —
эффект 256 на панели ограничен; оба варианта оставлены по решению пользователя
(«оба — попытаться»): проверка эффекта — на устройстве.

**П.2 — фон шрифтового списка в E-Ink-теме.** В блоке `[data-reader-theme="eink"]`
не было `--r-surface` → чёрные названия шрифтов на тёмном фоне. Добавлен
`--r-surface: #ffffff` (теперь объявлен во всех 5 темах).

**П.3 — межстрочный 1.0 подтверждён пользователем, изменений нет.**

**П.4 — статус-бар в полноэкранном режиме.** После того, как шторка временно
показывала статус-бар, он не прятался обратно: Capacitor StatusBar использует
современный `WindowInsetsController.hide()` — non-sticky. Механизм ROM
(полноэкранный режим Haoqing) — legacy `SYSTEM_UI_FLAG_FULLSCREEN|HIDE_NAVIGATION|
IMMERSIVE_STICKY` (=4102) с auto re-hide. Новый метод `setStickyImmersive`
(ReaderNativePlugin) ставит/снимает эти флаги поверх стандартного
StatusBar.hide()/show() (FoliateReader: при `inpx-reader-immersive` и при
unmount — снять).

**Wi‑Fi-плитка в меню читалки (новая задача).** Плитка «Настройки WiFi»
на домашнем экране M7 — кастомная страница настроек (тумблеры **Wi‑Fi /
Bluetooth / Режим полета / VPN**), а не штатная страница Wi‑Fi. По
декомпиляции Settings.apk (вытянут с устройства, `/system_ext/priv-app/
Settings/`): это фрагмент `com.android.settings.haoqing.HaoqingWirelessSettings`
в хосте `com.android.settings/.SubSettings` (intent `:settings:show_fragment`);
`SubSettings` **не exported** (SecurityException для сторонних uid) — плитка
домашнего экрана (SystemUI, uid system) открывает её напрямую. Для
сторонних приложений доступен exported-путь: activity
`Settings$HaoqingWirelessSettingsActivity` с vendor-акцией
`com.haoqing.action.wireless_SETTINGS` (тот же фрагмент, без разрешений) —
проверено live на M7: `am start -a com.haoqing.action.wireless_SETTINGS`
открыла нужную страницу. **Первая итерация была не та** (`ACTION_WIFI_SETTINGS`
— штатный список сетей): заменено на vendor-акцию. По согласованию в quick-меню
«День/ночь» **заменена плиткой «Wi‑Fi»**: нативный метод `openWifiSettings`
(ReaderNativePlugin) шлёт `com.haoqing.action.wireless_SETTINGS` через bridge
(`postNative`, добавлен в whitelist), `btn-wifi` в `generate-reader-html.mjs`
(замена `btn-day-night` в приложении; веб-шаблон сервера не тронут), i18n
`app.quickWifi`/`app.quickWifiHint` в RU+EN. Обработчик `btn-day-night` в
reader.js оставлен (плитки больше нет, код безвреден) — переключение темы
остаётся через точки тем в нижней строке меню. (В m7.8 `openWifiSettings`
удалялся как переключатель радио; возвращён — открывает страницу M7.)
Артефакты: `reference/haoqing/decoded/settings/` (Settings.apk + jadx-src),
скриншоты `builds/reports/m7_probe_*.png`.

**Не коммитить** до проверки пользователем (явное указание).

**APK:** `builds/debug/app-debug.apk`, SHA-256
`43bf585dca34978eea63302609c4ccb31e28d5fd8eb413d419559983b036012c`
(JDK 21; `npm run build:app` → `cap sync` → `assembleDebug`; node --check /
i18n-ключи / генератор HTML — OK). Проверка на M7 — пользователем.
Первая сборка этого entry имела SHA `7484d649…` (vendor-интент ещё не был
включён — `openWifiSettings` шлал штатный `ACTION_WIFI_SETTINGS`).

## 2026-11-09 — R1.13.0-m7.8 (доработка m7.7: 5 замечаний)

**Замечания пользователя.** (1) плитки Wi-Fi/BT открывают системное меню и BT
даже не переключается — другой подход; (2) выбор шрифта не перерисовывает
экран, названия смешиваются с текстом — прозрачность 100%; (3) межстрочный
не уходит ниже 1.2 — нужно до 1.0; (4) нижняя строка заезжает на статус-полосу;
(5) в сон не входит (20 мин).

**П.1 — Wi-Fi/BT. Технический тупик подтверждён на M7.** Приложение — обычное
(uid 10135), не системное. На Android 11 (API 30) вкл/выкл радио Wi-Fi
(`WifiManager.setWifiEnabled`) и BT (`BluetoothAdapter.enable/disable`) — только
для `android.uid.system` (Haoqing делает это лишь как `sharedUserId=system`).
Vendor-сервисы (`hq.hw`, `hq_addition`, `eink`) радио не выдают (только e-ink/
fast-draw/свойства). Интенты на ROM: Wi-Fi → полная страница настроек (тумблер
вверху), BT → «Подключённые устройства» **без** основного тумблера;
`ACTION_REQUEST_ENABLE`/`SETTINGS_PANEL` для BT не резолвятся. → По согласованию
пользователя плитки **заменены действиями ридера**: «Автолист» (вкл/выкл
автоперелистывания, подсветка `is-active` при включении) и «Перерисовка»
(полный e-ink refresh через существующий `refreshEinkScreen`). Сетевые
индикаторы остаются в строке состояния (`renderNetIcon`/`renderBtIcon` — только
статус). Удалены: `openWifiSettings`/`openBluetoothSettings` (Java/TS/bridge),
плитки `#btn-wifi`/`#btn-bt`, `syncQuickNetTiles()`, i18n `app.quickWifi`/
`app.quickBt`/`app.quickSettings` (+ новые `app.quickAutoFlip`/`app.quickEink`).

**П.2 — фон списка шрифтов.** Корневая причина: переменная `--r-surface`
использовалась в `.rs-selectx-list` и `.rq-fontchip-list`, но **нигде не
объявлена** → `background:var(--r-surface)` = transparent → текст книги
просвечивал сквозь список. Объявлено `--r-surface` для всех 4 тем
(`:root`/light/sepia/night) + e-ink-вариант уже есть (`--lite-surface`). После
выбора шрифта в чип-списке добавлен `requestEinkPanelRefresh()` (полная
перерисовка, убирает шлейф).

**П.3 — межстрочный до 1.0.** `rs-line-height` min 1.2→1 (генератор), clamp
степпера `bumpLineHeight` 1.2→1.0, clamp `inpx-set-line-height` 1.2→1.0
(и max 2.2→2.4 для согласованности со слайдером).

**П.4 — нижняя строка на статус-полосу.** В m7.6 `body.is-immersive #reader-body
{ bottom:0 }` выводил последнюю строку текста *под* прозрачную статус-полосу.
Возвращён нижний отступ `bottom:var(--r-status-h)` — строка больше не
пересекается с полосой (честно, строка «до дна» из м7.6 убрана).

**П.5 — сон. Корневая причина найдена и устранена.** В reader.js есть
**Web Wake Lock API** (`navigator.wakeLock.request('screen')`): он запрашивался
на **каждый `touchstart`** и в обработчике `release` **снова запрашивался** —
экран держался включённым навсегда. Проверка на M7: окно MainActivity имело флаг
`KEEP_SCREEN_ON`, `mUserActivity` не сбрасывался, экран не гас. Фикс:
`readerNeedsScreenOn()` — lock теперь держится **только** при TTS (Android
останавливает речь невидимой вкладки — исходный намеренный кейс) или при
включённом автолисте; `toggleAutoFlip` переоценивает lock. Обычное чтение lock
не держит → работает штатный таймаут сна ОС (M7 = 10 мин).

**Проверка (M7, live, по прямому разрешению).** `node --check` / `npm run lint`
(tsc) / `npm test` — 480/480. APK собран (JDK 21), установлен. На устройстве:
- книга открывается без зависания (нет `ReferenceError`, позиция 48%/глава 7);
- **сон:** после запуска без действий экран сам ушёл в `mWakefulness=Asleep`,
  `Display Power: OFF`; окно читалки **без** `KEEP_SCREEN_ON`, `Wake Locks:0`;
- меню 5×2: Автолист/Перерисовка на месте (Wi-Fi/BT убраны), чип шрифта +
  степпер межстрочного в нижней строке; степпер доходит до 1.0;
- нижняя строка текста не пересекается со статус-полосой.
(Тестовые тапы степпера сдвинули страницу и оставили межстрочный 1.0 вместо
исходных 1.2 — пользователю вернуть через степпер.)

**APK:** `builds/debug/app-debug.apk`, SHA-256
`a9aa09f821f4adcde3e9f46fa780d503861d0be58137ed81c7c8264dc8380c62`

## 2026-11-09 — R1.13.0-m7.7 (задача 6: меню ридера — 5×2 плитки + шрифт/межстрочный)

**Задача.** В меню ридера: плитки Wi-Fi и BT (10 плиток = 5×2); внизу, левее
размера шрифта — выбор шрифта; правее тем — «что-нибудь» (согласовано:
межстрочный интервал).

**Как в Haoqing.** У Haoqing (`android:sharedUserId="android.uid.system"`)
`setWifiEnabled` работает; в UI читалки (TTS/шрифты/экспорт) нет Wi-Fi-кнопки —
она лишь открывает `android.settings.WIFI_SETTINGS` при офлайне. Полноценного
эталона для переноса нет — реализация самостоятельная по тому же принципу
(системная панель).

**Ограничения (подтверждено по манифесту/коду Haoqing, без копирования).**
Android 11 запрещает стороннему приложению вкл/выкл Wi-Fi/BT (`setWifiEnabled` —
только системные; `Adapter.enable()` — SecurityException). Тап по плитке =
открытие системной панели (один доп. тап по тумблеру там); состояние плитки —
подсветка `is-on` (Wi-Fi: `NetworkCallback` transport=wifi, BT: `bluetooth_on`
опрос — каналы уже есть от строки состояния, добавлен только `syncQuickNetTiles()`
в `renderNetIcon`/`renderBtIcon`).

**Реализация.**
- Натив `ReaderNativePlugin.java`: `openWifiSettings()` /
  `openBluetoothSettings()` → `startActivity(Settings.ACTION_WIFI_SETTINGS /
  ACTION_BLUETOOTH_SETTINGS)` (без новых разрешений).
- Мост: `readerNative.ts` (+whitelist), `reader-native-bridge.js` —
  `openWifiSettings()`/`openBluetoothSettings()`.
- `generate-reader-html.mjs`: после `btn-settings` — плитки `#btn-wifi`/`#btn-bt`
  (иконки: wifi-арки, BT-глиф); в `.rq-row`: левее size — чип `#rq-font-family-btn`
  + inline-список `#rq-font-family-list` (системные/офлайн-семейства), правее тем
  — степпер `¶− 1.6 ¶+` (`#rq-lh-dec/inc`, `#rq-lh-val`).
- `reader.js`: `openRqFontList`/`closeRqFontList`/`renderRqFontChip` (inline-список
  в стиле `rs-selectx`, выбор → `S.font` + штатный `<select rs-font-family>` +
  `applySettings`); `bumpLineHeight` (1.2–2.4, шаг 0.1, через штатный
  `rs-line-height` input → `requestApplySettings`); тап плитки → `open*Settings`
  (без автоскрытия — поверх откроется системный экран); `syncQuickNetTiles()`.
  `refreshSettingsUI` синхронизирует чип и `rq-lh-val`.
- `reader.css`: `.rq-tiles` → `repeat(5)` (и в `@media(max-width:640px)` — M7
  viewport ~618px); стили `.rq-tile.is-on` (акцент, e-ink-вариант),
  `.rq-fontchip*` (чип + список вверх, `position:absolute`, e-ink-вариант),
  `--r-quick-h` ResizeObserver учитывает рост.
- i18n: `app.quickWifi`/`app.quickBt`/`app.quickFont` (ru+en); исправлен пропущенный
  `app.statusWifi` в EN (п.5 задачи 3 — сборщик падает на пропущенных ключах).

**Проверка.** `node --check reader.js` — чисто; `npm run lint` — чисто;
`npm test` — 480/480; APK собран (JDK 21) и установлен на M7.
**Баг (найдён live-проверкой):** книга зависала на «Загрузка книги…» —
`Uncaught ReferenceError: syncQuickNetTiles is not defined` (reader.js:2385):
в первую ревизию попали только вызовы `syncQuickNetTiles()` в
`renderNetIcon`/`renderBtIcon`, а определение функции было потеряно; сбой
при init модуля рвал ридер молча (синтаксис валиден, `node --check` не
ловит). Фикс: определение `syncQuickNetTiles()` возвращено; после пересборки
книга открывается (live-проверка на M7: страница + меню 5×2, подсветка BT,
степпер межстрочного, список чипа шрифта — работают; ошибок в logcat нет).
Live-проверка остального — пользователем: тап плитки → системная панель,
смена шрифта через чип.

**APK:** `builds/debug/app-debug.apk`, SHA-256
`50d8cdcc6eab60c912af48d4d5f51b85e22fe72d956147ba637d282ed42340e9`

## 2026-11-09 — R1.13.0-m7.6 (задача 2.1: ещё одна строка снизу в полноэкранном режиме)

**Задача.** «Сверху всё хорошо, снизу можно еще одну строку уместить» (полноэкранный
режим по умолчанию).

**Реализация.** `reader.css`: `body.is-immersive #reader-body` → `bottom:0`
(обычный и fixed-layout варианты). Область чтения в immersive-режиме теперь
доходит до самого низа экрана; строка состояния ридера остаётся
`position:fixed; bottom:0; background:transparent; pointer-events:none`
(z-index 210) и лежит поверх нижнего края текста с текст-тенью — выигрывается
одна строка. Статус-полоса и так не перекрывала клики (`pointer-events:none`),
листание по нижнему краю не блокируется.

**Проверка:** `npm run lint` — чисто; `npm test` — 480/480; APK собран и
установлен на M7 (live-проверка — пользователем).

**APK:** `builds/debug/app-debug.apk`, SHA-256
`5ec36852ff619c9e5904336e0d3676cded2bb2d5e013436631f55c9ba3ec7327`

## 2026-11-09 — R1.13.0-m7.5 (задача 3: строка состояния — часы/батарея/wifi/глава/страницы)

**Задача.** Раскладка строки состояния: слева — часы, затем иконка батареи,
затем значок Wi-Fi (если подключён); по центру — название главы; справа —
«прочитано / всего страниц».

**Реализация.**
- Натив `ReaderNativePlugin.java`: `getBatteryState()` (sticky-бroadкаст
  `ACTION_BATTERY_CHANGED`: уровень 0–100 + `charging`), `getNetworkTransport()`
  (`ConnectivityManager` → wifi/cellular/other/none), `getBluetoothEnabled()`
  (`BluetoothAdapter.isEnabled()`; при `SecurityException` — fallback на
  `Settings.Global "bluetooth_on"`, без разрешений; M7 live: `isEnabled()`
  падает «Need BLUETOOTH permission»), события `batteryChange`/`networkTransport`
  (BroadcastReceiver + NetworkCallback, регистрация в `load()`, снятие в
  `handleOnDestroy()`).
- Мост: `FoliateReader.tsx` форвардит события в iframe
  (`inpx-native-event`), `readerNative.ts` — типы + whitelist,
  `reader-native-bridge.js` — `getBatteryState()`/`getNetworkTransport()`/
  `getBluetoothEnabled()` + кастом-события `inpx-native-battery`/
  `inpx-native-network`.
- Шаблон `generate-reader-html.mjs` (→ `index*.html`, v=b379e4c779b2):
  слева часы → батарея (SVG 30px: корпус + rect-заполнение по уровню +
  молния при зарядке) → wifi (виден только при transport=wifi) → bluetooth
  (виден только когда адаптер включён); центр — глава; справа —
  «N / M» (+опц. процент/осталось в главе).
- `reader.js`: часы по умолчанию **вкл** (обновление каждые 10 с), процент —
  **выкл** (тумблер остался, при вкл. идёт справа); батарея/wifi — событийно
  (без опроса), bluetooth — опрос при запуске/return-на-экран/раз в минуту;
  браузер — `navigator.getBattery()`, wifi/bt скрыты.
  **Баг (найдён live-проверкой):** wifi/bt — `<svg>`, у SVG-элементов нет
  отражаемого `.hidden` — `el.hidden = false` не снимал атрибут `hidden`,
  CSS `[hidden]{display:none !important}` скрывал их всегда; фикс
  `toggleAttribute('hidden', …)`.
- **Полноэкранный режим по умолчанию в APK**: при запуске страницы ридера
  `appImmersive=true` (postMessage host + `is-immersive` + chrome-hidden);
  плитка «Весь экран» остаётся переключателем (M7, по запросу пользователя).
- `reader.css`: `.rss-battery` (30px) / `.rss-bat-*` / `.rss-wifi` / `.rss-bt`
  (монохром, e-ink-совместимые).
- i18n: `app.statusBattery`/`app.statusWifi`/`app.statusBluetooth` (ru+en).

**Проверка:** `npm run lint` — чисто; `npm test` — 480/480; APK собран и
установлен на M7. Live-проверка строки состояния (по прямому разрешению):
`12:02 · батарея(молния) · wifi · bluetooth | Глава … | 173/392` — все
иконки на месте.

**APK:** `builds/debug/app-debug.apk`, SHA-256
`7b890daf746215b016f25bd673ce7737e8422ac331184772d43e8dba2aca9d36`

## 2026-11-09 — R1.13.0-m7.4 (задача 2: полноэкранный режим)

**Задача.** Полноэкранный режим: заполнить место вверху (зона системного
статус-бара) и немного расширить снизу; устранить «пустую полосу» на e-ink
после скрытия статус-бара (симптом Haoqing, `fullscreen-analysis.md`).

**Как воспроизводится.** Плитка «Весь экран» уже была (toolbar →
`inpx-reader-immersive` → `StatusBar.hide/show`), но: (а) не было полного
e-ink refresh после смены insets; (б) CSS-отступы не нольились. Добавлено:
- `android/.../M7EpdRefresh.java` (новый) — e-ink refresh M7 (rk356x) через
  скрытый статический `View.setHqEinkUpdateMode(int)` (full=2, part=7, fast=0,
  реализация RK356xImpl Haoqing) + HiddenApiBypass. Детект:
  `ro.board.platform == "rk356x"` ИЛИ бренд/модель Haoqing/MEEBOOK.
  **Подтверждено на M7: `supported=true`** (logcat) — API резолвится из
  обычного приложения, риск из отчёта снят.
- `ReaderNativePlugin.java`: `refreshEinkScreen` — Onyx-провайдер, затем M7;
  `getDeviceInfo` — поле `m7EpdRefresh`.
- `FoliateReader.tsx`: после `StatusBar.hide()/show()` при `einkActive` —
  `refreshEinkScreen()` (аналог `fullscreen_flush` Haoqing).
- `reader.css`: `body.is-immersive` → `--r-safe-top:0; --r-safe-bottom:0;
  --r-bottom-reserve:max(0px, var(--r-status-h))` — область чтения на весь
  экран (сверху до края; снизу — только за вычетом статус-полосы ридера).

**Проверка:** `npm run lint` — чисто; `npm test` — 480/480; APK собран и
установлен на M7 (live-проверка UI — пользователем).

**APK:** `builds/debug/app-debug.apk`, SHA-256
`4c0b65973f35b0739f471602265d9c28e1e10d16c5180b71f96db9a647a9815f`

## 2026-11-09 — R1.13.0-m7.3 (задача 1: меню выбора шрифта + офлайн-шрифты)

**Проблема.** На M7 «Шрифт»/«Начертание» в настройках — системные `<select>`:
на Chromium 116 e-ink WebView нативный popup не рендерится (моргает при нажатии,
не открывается). Кроме того, «Google-шрифты» требовали сети
(fonts.googleapis.com), офлайн все шрифты сливались в системный дефолт.

**Реализация.**
- `public/inpx-reader/reader.js`: DOM-пикер `enhanceSelectBox`/`closeRsSelectx`
  (строки ~762-856) — раскрываемый список вместо нативного popup: список inline
  в потоке (не `position:absolute`), заголовки групп из `o.parentNode`
  (`Array.from(select.options)` — `for...of` по HTMLCollection не работает на
  Chromium 116), выбор = `select.value + change`, закрытие по клику вне/Escape.
  Вызывается в `refreshSettingsUI` для `rs-font-family`/`rs-font-weight`;
  закрывается в `finishClosePanel`.
- `public/inpx-reader/reader.css`: стили `.rs-selectx*` + e-ink-варианты
  (`html[data-eink="1"]`).
- Офлайн-шрифты: `public/inpx-reader/fonts/` — **96 woff2** (12 семейств:
  PT Serif, PT Sans, Literata, Merriweather, Noto Serif, EB Garamond, Spectral,
  IBM Plex Serif, Roboto, Fira Sans, IBM Plex Sans, Commissioner;
  cyrillic/cyrillic-ext/latin/latin-ext × 400/700) + сгенерированный
  `reader-fonts.css` (`@font-face`, `unicode-range`, `font-display:swap`).
  `scripts/bundle-reader-fonts.mjs` — воспроизводимый бандлер (запуск один раз,
  сеть; результат коммитится). `googleFontCssUrl()` (reader.js:688) теперь
  отдаёт локальный `/inpx-reader/fonts/reader-fonts.css` — все 3 точки
  подключения (head, iframe Foliate, @import) работают офлайн; реестры
  семейств и механизм не трогались. Пересобраны `index.html`/`index.en.html`
  (`npm run sync:reader`).

**Проверка.** `node --check reader.js` — чисто; сборка `npm run build:android`
— успешно, APK установлен на M7 (WebView 116, Wi-Fi выкл). Live-проверка
меню и смены шрифта — выполнена пользователем вручную, работает.

## 2026-11-08 — R1.13.0-m7.2 (задача 9.3: физические кнопки M7)

**Задача.** Верхняя кнопка = предыдущая страница, нижняя = следующая; долгое
нажатие = ускоренная прокрутка; переназначение действий; отключение обработки.

**Исходная находка (этап 3).** Кнопки листания M7 — отдельное input-устройство
`gpio-keys` (raw 603/604 → OEM keylayout `HAOQING_PAGE_UP/DOWN`). Проверено на
устройстве: обычное приложение INPX получает их как стандартные **keyCode 92
(PAGE_UP)** и **93 (PAGE_DOWN)** — не громкость.

**Реализация.** INPX уже имел весь мост (и он включён при открытии ридера):
`FoliateReader.tsx:301` capture → `MainActivity.dispatchKeyEvent` → событие
`reader-volume-key` → `handleVolumePageTurn` (next/prev + инверсия + chrome-hide +
e-ink-перерисовка). Добавлена только обработка PAGE-кнопок:
- `android/app/src/main/java/ru/inpx/bookreader/MainActivity.java` `dispatchKeyEvent`:
  `KEYCODE_PAGE_UP`→"prev", `KEYCODE_PAGE_DOWN`→"next" (VOLUME-ветки сохранены для
  BOOX/Onyx).
- `public/inpx-reader/reader.js`: настройка «Кнопки листания» расширена значением
  `off` (валидация строка 893, кнопка UI, guard `if (S.volumeKeys === 'off') return`
  в `handleVolumePageTurn`).
- `public/inpx-reader/reader-i18n-ru.json` / `-en.json`: `app.volumeKeys`
  («Кнопки листания»/«Page keys»), обновлён `app.volumeKeysHint`, добавлен
  `app.volumeKeysOff` («Выкл»/«Off»). Пересобран `index.html`/`index.en.html`
  (`npm run sync:reader`, v=3df6688e49a4).

**Проверка:** `npm run lint` — чисто; `npm test` — 480/480; live-тест на M7: нижняя
кнопка → keyCode 93 → переход 31→42 (logcat + скриншоты `builds/reports/m7-btn-verified.png`,
`m7-93-final-before/after.png`); долгое нажатие даёт автоповтор (ускорение); «Выкл»
отключает листание кнопками при рабочем тапе. Конфликта с сенсором нет.

**APK:** `builds/debug/app-debug.apk`, SHA-256 `09befb10b5e1971cfcd3322a075259535d7fb208c1ee2dfd1545cfa4915bb741`

## 2026-11-08 — R1.13.0-m7.1 (по согласованию пользователя: «Полифил + пересборка»)

**Проблема.** На MEEBOOK M7 (WebView 116.0.5845) любое открытие книги падало:
`TypeError: Object.groupBy is not a function` (потом `Map.groupBy`) в
`public/foliate/epub.js` — функции из ES2024, появились только в Chromium 122+.
Симптом: «Загрузка книги…» → молчаливый возврат на Главную (без диалога ошибки).

**Причина.** `foliate/epub.js` — синхронизируется с сервера (`scripts/sync-foliate-assets.mjs`),
править нельзя (перезапишется). WebView M7 (116) не обновляется.

**Исправление.** Полифилы `Object.groupBy` и `Map.groupBy` в начале
`public/inpx-reader/bootstrap.js` (файл приложения, генератор не перетирает;
его hash входит в версию ассетов ридера, кэш WebView сбрасывается сам).

**Изменённые файлы:** `public/inpx-reader/bootstrap.js` (+26 строк, только полифилы).
Ничего больше в исходниках не менялось.

**Проверка на M7 (по ADB):**
- открытие «Продолжить чтение» — книга открылась, позиция восстановлена (стр. 26/457, 5%)
- перелистывание тапами: 26 → 27 → 28, ошибок в logcat нет
- тулбар (название, глава, %, закладка), меню-плитки (Оглавление/Закладки/Заметки/Поиск/
  Озвучка/День-ночь/Весь экран/Настройки), A−/A+, темы, лист настроек (Текст / Цвета и тема /
  Страница / Строка состояния / Управление / Озвучка / Прочее / Сбросить) — работают
- скриншоты: `builds/reports/m7-reader-fix2.png`, `p1.png`, `p2.png`,
  `m7-reader-menu.png`, `m7-reader-settings.png`

**Остались (осознанно, вне этой правки):** в `pdfjs/pdf.mjs` есть `Promise.withResolvers`
(только в редакторе аннотаций PDF) и `Float16Array` (есть гвард `isFloat16ArraySupported`) —
на чтение EPUB/FB2 не влияют; полифил для PDF-редактора добавить, если потребуется.

**APK:** `builds/debug/app-debug.apk`, SHA-256 `58557d5c57274f058db300f62242a484efdce4664cfc2188895a530d8d32edf9`