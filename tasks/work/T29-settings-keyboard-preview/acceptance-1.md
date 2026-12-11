ВЕРДИКТ: ПРИНЯТО

Слот: /workspace/ustno-keyboard/.work/slot1, ветка task/T29-settings-preview, изменения не закоммичены (git не менял).

## Что проверено
- `check.sh` на слоте: `CHECK OK (пропущено: компиляция Kotlin, тесты, сборка APK)`.
- `git status`: 6 измененных файлов, новые каталоги `dev/ustno/keyboard/preview` (main и test), два `ustno_preview_strings.xml`. Список совпадает с разделом 3 спеки, лишних файлов нет.
- Новые файлы сверены с кодовыми блоками спеки автоматически: `OverridePrefsTest`, оба xml, `PreviewPrefs`, `KeyboardPreview`, `PreviewScope`, `PreviewMode`, `KeyboardPreviewState`, `KeyboardPreviewBuilder`, `PreviewKeyboardView` совпадают дословно. `KeyboardScalePreference.kt` и `KeyboardPreviewPanel.kt` отличаются от блоков спеки только строкой шага 21/22 (`showModeSwitcher = true`), как и должно быть. Правки `Settings.java`, `FoldableUtils.kt`, `SearchScreen.kt`, `AppearanceScreen.kt`, `PreferencesScreen.kt` совпадают с шагами 3-5, 16-20.

## Критерии приемки (раздел 7)
1. Файлы как в шагах, других изменений нет: выполнен (git status, сверка блоков).
2. Нет MainKeyboardView/PointerTracker/KeyboardSwitcher/LatinIME в коде: выполнен (grep: одна строка комментария PreviewKeyboardView.kt:21). Нет записи в prefs, логов текста, звука, вибрации, INTERNET (grep по манифесту пуст): выполнен.
3. `Settings.setPreviewValues` вызывается только из `PreviewScope.kt:16,22`; вход/выход парой, `scope.enter()` всегда сопровождается `leave` в `finally` (KeyboardPreviewBuilder.kt:55-69, PreviewKeyboardView.kt:41-48, 103-110): выполнен.
4. `KeyboardLayoutSet.onKeyboardThemeChanged()` до (Builder:58) и после (Builder:67, в finally) каждой сборки: выполнен.
5. Диалог пишет в prefs только в `done`-замыканиях по «ОК» (читают `positions`); при отмене/«назад» ничего не пишется: выполнен.
6. Панель: "appearance" развернута, "preferences" свернута, скрыта при `dialogs > 0`, отступ `safeDrawing.only(Bottom)` (KeyboardPreviewPanel.kt:34-41): выполнен.
7. Строки ru/en, заголовки `SPDX-License-Identifier: GPL-3.0-only` во всех новых файлах: выполнен.
8. `CHECK OK`: выполнен; честность отчета по компиляции проверить по report оркестратором.

## Компилируемость (чтением)
Сверены по коду слота: конструктор `KeyboardView(Context, AttributeSet, int)` публичный, класс не final, `onDraw` protected, `invalidateKey`, `deallocateMemory`, `getKeyboard`, `setKeyboard` есть; `Key.isOnKey/onPressed/onReleased/hasPreview/isSpacer/getLabel/getX/getY/getWidth/getHeight`; `Keyboard.getSortedKeys/mOccupiedWidth/mOccupiedHeight`; `SettingsValues(Context, SharedPreferences, Resources, InputAttributes)`; `InputAttributes(EditorInfo, boolean, String)`; `KeyboardLayoutSet.Builder(Context, EditorInfo?, SettingsValues?)`, `setKeyboardGeometry`, `setSubtype`, `build`, `onKeyboardThemeChanged` (companion); `KeyboardTheme.mStyleId` (@JvmField); `ResourceUtils.getKeyboardHeight`; `RichInputMethodSubtype.get`; `SubtypeSettings.getSelectedSubtype(prefs)`; `Colors.get(ColorType)`; `R.attr.keyboardViewStyle`; `Log.e(tag,msg,Throwable)`; поля `mOneHandedMode*`, `mFloating*`, `mKeyPreviewPopupOn`. `Settings.java` уже импортирует `Nullable`. Параметры `SearchSettingsScreen`: `previewScreen`, `previewExpanded` стоят до `content`, остальные вызовы с хвостовой лямбдой (Main/Debug/VoiceInput) не ломаются. Mockito в тестовых зависимостях есть (build.gradle.kts:291). Тест `OverridePrefsTest` осмыслен (подмена, чтение из базы, contains, отсутствие `edit()`).

## Замечания (не блокируют)
- `SettingsValues.java:296-297` читает `isFloatingKeyboardEnabled(context)`/`readFloatingWidth(context)` из настоящих prefs, мимо `OverridePrefs`: на предпросмотр влияет только при подмене ключей плавающей клавиатуры, ползунков масштаба это не касается.
- `readUseContactsEnabled` может один раз записать в настоящие prefs (описано в спеке 2.1 п.2).

## Не проверено
Компиляция Kotlin/Java, запуск тестов, внешний вид и поведение на телефоне (сборка на GitHub, проверка владельца по разделу 6 спеки). Временные файлы не оставлены.
