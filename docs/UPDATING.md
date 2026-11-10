# Как обновить inpx-book-reader при новом релизе автора

Актуально: 2026-11-10. Рабочая ветка — `feature/meebook-m7`.

Обновление = **merge** `upstream/master` в нашу ветку (не rebase — сохраняем
историю M7; не pull на master).

## Связка (почему так)

- **Два репозитория**:
  - читалка: `D:\Development\inpx-book-reader`, `upstream = Habsaec/inpx-book-reader`;
  - сервер: `D:\inpx-library-server` (junction → `D:\Development\inpx-library-server`),
    `Habsaec/inpx-library-server`.
- **Генератор читалки тянет шаблоны с сервера.** `npm run build:app` запускает
  `scripts/generate-reader-html.mjs`, который читает `src/templates/library.js`
  (`renderReader`), `src/templates/reader-chrome.js`, `src/locale-bundles.js`
  из `D:\inpx-library-server`. Если автор поменял шаблон ридера на сервере,
  генератор может упасть («…not found in the server template» / «Reader HTML
  uses a key missing from reader-i18n-*.json») — это сигнал чинить генератор
  и i18n, а не «прогонять дальше».
- `public/inpx-reader/index.html` / `index.en.html` — **генерируемые**
  артефакты (коммитятся, но пересобираются каждым `build:app`);
  не редактировать руками.
- Мы живём на `feature/meebook-m7`, отклонившейся от master. Новые коммиты
  автора часто трогают те же файлы (например `2d92a70` тронул `reader.js`,
  `generate-reader-html.mjs`, `index*.html`) → конфликты обязательны,
  разрешаются по смыслу.

## Шаги

### 0. Посмотреть, что изменил автор

```
git fetch upstream
git log --oneline feature/meebook-m7..upstream/master     # новые коммиты
git diff --stat feature/meebook-m7...upstream/master      # какие файлы
```

Прицелиться на перекрытие с M7-файлами, которые мы меняли:
`public/inpx-reader/reader.js`, `scripts/generate-reader-html.mjs`,
`src/components/FoliateReader.tsx`,
`android/app/src/main/java/ru/inpx/bookreader/ReaderNativePlugin.java`,
`public/inpx-reader/reader-i18n-ru.json` / `-en.json`,
`public/inpx-reader/reader.css`.

### 1. Обновить сервер (до/вместе с читалкой)

Генератор зависит от файлов сервера. Если новый релиз тронул ридер-UI/строки:

```
git -C /d/inpx-library-server fetch
git -C /d/inpx-library-server pull
```

> Если шаблон `library.js` / `reader-chrome.js` изменился — regex-замены в
> `generate-reader-html.mjs` могут перестать совпадать. Подправлять
> генератор под новый шаблон, а не править `index*.html` руками.

### 2. Merge upstream в M7-ветку

```
git checkout feature/meebook-m7
git merge upstream/master
```

Разрешать конфликты:

- **Генерируемые** `index.html` / `index.en.html` — **не править руками**.
  Разрешаешь конфликт в источнике (генератор, i18n, серверные шаблоны) и
  перегенерируешь (шаг 3).
- `reader.js`, `generate-reader-html.mjs`, `FoliateReader.tsx`,
  `ReaderNativePlugin.java` — **смысловой merge**: сохранить M7-функции
  (per-app e-ink A2/256, sticky immersive, Wi‑Fi плитка на vendor-акции,
  font picker, статус-бар) **плюс** изменения автора. Не брать «одну
  сторону» целиком.
- i18n `reader-i18n-ru.json` / `-en.json`: у обоих сторон могли появиться
  ключи — **объединить**, не терять (генератор падает на недостающем ключе;
  оба файла).

### 3. Перегенерировать и прогнать проверки

```
npm run build:app
```

Цепочка: `sync-foliate-assets` → `sync-shared-reader` → все `verify-*` →
`generate-reader-html.mjs` → `vite build`. Исключение генератора — чиним по
шагам выше, дальше не прогоняем.

### 4. Собрать APK и проверить

```
npm run build:android
```

(= `build:app` → `npx cap sync android` → `gradlew.bat assembleDebug`; JDK 21
из `development/tools/jdk21`.) Копия APK в `builds/debug/` + SHA-256 в
`docs/change-log.md`. Проверка UI на M7 — пользователем (ADB-тапы/скриншоты
только по прямому распоряжению).

### 5. Версия + фиксация

- Если автор выкатил новую версию — поднять `versionName` / `versionCode` в
  `android/app/build.gradle`.
- Записать в `docs/change-log.md`: что смержили, что сломалось, SHA APK.
- Коммит. **Push — только с явным разрешением.**

## Постоянные ограничения

- Два репозитория: сервер обновлять вместе с читалкой — генератор зависит.
- `index*.html` — генерируемые: пересобирать, не редактировать.
- Не обновлять зависимости «про запас».
- Не менять `applicationId` (`ru.inpx.bookreader`).
- Без прямого разрешения: commit/push/reset/clean/смену ветки не выполнять.