# Критика 2: T29 Живая клавиатура в настройках

ВЕРДИКТ: НА ДОРАБОТКУ

Проверено по коду основной копии. Все 9 блокирующих замечаний критики 1 закрыты по существу, подход (`PreviewKeyboardView : KeyboardView`, `Settings.setPreviewValues` на время сборки и `onDraw`, `OverridePrefs`, `onKeyboardThemeChanged`) рабочий. Остался один блокирующий дефект: он ломает компиляцию.

## Что подтверждено
- Все «найти» шагов 3, 4, 5, 16-20 встречаются ровно один раз (`Settings.java` импорты 17-18 и `getValues`, `FoldableUtils.isFolded`, `SearchScreen.kt` импорт/сигнатура/`Scaffold` в `SearchSettingsScreen`, `AppearanceScreen.kt:100-102`, `PreferencesScreen.kt:89-91`). `Looper` в `Settings.java` не импортирован, импорт нужен.
- Существуют и сигнатуры совпадают: `KeyboardView(Context, AttributeSet, int)`, `setKeyboard`, `invalidateKey`, `deallocateMemory`, `getKeyboard`; `Key.isOnKey/onPressed/onReleased/getLabel/hasPreview/isSpacer/getX/getY/getWidth/getHeight`; `Keyboard.getSortedKeys/mOccupiedWidth/mOccupiedHeight`; `KeyboardLayoutSet.Builder`, `setKeyboardGeometry`, `setSubtype`, `getKeyboard(KeyboardElement)`, `onKeyboardThemeChanged` (companion, чистит `keyboardCache`, `uniqueKeysCache`, парсер, `needsReload`); `KeyboardTheme.getKeyboardTheme` (`@JvmStatic`), `mStyleId`; `ResourceUtils.getKeyboardHeight(Resources, SettingsValues)`; `RichInputMethodSubtype.get`; `SubtypeSettings.getSelectedSubtype(prefs)`; `InputAttributes(EditorInfo, boolean, String)`; `SettingsValues(Context, SharedPreferences, Resources, InputAttributes)`; `ColorType` в `latin.common` (`KEY_PREVIEW_*`, `MAIN_BACKGROUND`); `Colors.get`; `Context.prefs()`; `Log.e(String?, String, Throwable?)`; `R.attr.keyboardViewStyle`, `R.drawable.ic_arrow_left`; Mockito 5.23 и JUnit в зависимостях; Compose BOM 2025.11 (`AndroidView(onRelease)`), Kotlin 2.4 (`entries`).
- `forcibleKeyboardCache` не участвует в поиске (ищется только `keyboardCache`), так что очистки одного `keyboardCache` достаточно.
- `getValues()` проверяет `sPreviewValues != null` первым: тесты без Android-Looper не затронуты.
- Ключи масштаба диалога (`createPrefKeyForBooleanSettings(baseKey, i, dimensions.size)`) совпадают с теми, что читает `Settings.readHeightScale` и аналоги.
- Замена `KeyboardScalePreference.kt` соответствует прежнему файлу (импорты, `done`, `Preview`); пишет в prefs по-прежнему только по «ОК».

## Блокирующее

1. **Шаг 17 (`SearchScreen.kt`): новые параметры после `content` ломают вызовы с хвостовой лямбдой.** `content` сейчас последний параметр, и его передают хвостовой лямбдой: `MainSettingsScreen.kt:48-52`, `dev/ustno/keyboard/settings/VoiceInputScreen.kt:22-26` (и, вероятно, `DebugScreen.kt:45`). После правки последним станет `previewExpanded: Boolean`, лямбда будет привязана к нему: ошибка компиляции в 2-3 файлах, которых нет в разделе 3. → Поставить `previewScreen` и `previewExpanded` **до** `content` (между `settings` и `content`), `content` оставить последним. Исправить и заменяемый текст шага 17, и пояснить в шаге, что остальные вызовы (с именованными параметрами) не меняются. Проверить `DebugScreen.kt` и сказать явно.

## Пожелания (не блокируют)

2. `SettingsValues.readUseContactsEnabled` (`SettingsValues.java:~407-414`) при включенных контактах и без разрешения делает `prefs.edit().putBoolean(PREF_USE_CONTACTS,false).apply()`; через `OverridePrefs` это идет в настоящие prefs. Это один раз (после записи значение уже false) и тот же эффект, что у настоящей клавиатуры, но формулировка «предпросмотр никогда не пишет» неточна. Либо смягчить текст (раздел 2.1 п.2, критерий 2), либо в `OverridePrefs` вернуть `edit()` без записи (не обязательно).
3. `KeyboardIconsSet` (глобальный, `loadIcons`) при каждой сборке перезагружается с контекстом предпросмотра (`needsReload` ставится очисткой кэша). Настоящая клавиатура перезагрузит значки сама при следующей сборке, но если ее окно видно одновременно, значки подменятся до ее перестроения. Достаточно одной фразы в разделе 2.1 п.3 или в проверке на телефоне.
4. Сборка по каждому изменению очищает кэш парсера раскладок (`LayoutParser.clearCache`): разбор раскладки идет заново примерно 10 раз в секунду при перетаскивании. Для рисунка допустимо, но на слабом телефоне может быть заметно; добавить в проверку на телефоне пункт «плавность при перетаскивании».
5. В `KeyboardPreviewState` mode «FOLDED», выбранный на складном, при сохранении состояния и не-складном не появляется; замечание в шаге 13 уже есть. Ничего не нужно.

## Итог
После исправления п.1 (перестановка параметров) спеку можно принимать: остальное проверено чтением кода, расхождений с сигнатурами нет, критерии готовности и «не делать» достаточны для слабого исполнителя.
