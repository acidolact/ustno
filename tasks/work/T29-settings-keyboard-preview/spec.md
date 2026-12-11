# T29. Живая клавиатура в настройках (предпросмотр)

Рабочая копия: слот, который назначит оркестратор. Все пути ниже от корня рабочей копии. Шаги выполнять строго по порядку, части a, b, c, d, e по очереди.

## 1. Цель
В настройках показывается рисунок настоящей клавиатуры (те же классы, что рисуют клавиатуру на телефоне), который меняется при изменении настроек. Три места: (c) диалог масштаба: клавиатура над ползунками, меняется при перетаскивании, до «ОК» ничего не записывается; (d) закрепленная панель внизу экранов «Внешний вид» (развернута по умолчанию) и «Настройки» (свернута); (e) переключатель «Сейчас / Ландшафт / Сложен» над рисунком. Это только рисунок: ничего не печатается, тестового поля нет, звука и вибрации нет, в приложения ничего не вводится. Нажатие на клавишу рисуется: клавиша подсвечивается и над ней появляется увеличенная метка (если включена настройка «всплывающая подсказка»).

## 2. Контекст

### 2.1 Принятые решения (все критика 1 закрыта здесь)
1. **Клавиатуру рисует не `MainKeyboardView`, а новый `PreviewKeyboardView` (наследник `KeyboardView`).** Причина: конструктор `MainKeyboardView` вызывает статический `PointerTracker.init(...)` (`app/src/main/java/helium314/keyboard/keyboard/MainKeyboardView.java:160`), который подменяет `sDrawingProxy`/таймер настоящей клавиатуры; `showKeyPreview` берет `KeyboardSwitcher.getInstance().getWrapperView().getWidth()` (`:386`, без `LatinIME` будет NPE). `KeyboardView` (родитель) рисует клавиши, фон, подсказки и значки теми же методами (`onDrawKey`, `onDrawKeyTopVisuals`), не обращается ни к `PointerTracker`, ни к `KeyboardSwitcher`, ни к `LatinIME`, а его стиль `KeyboardView.*` является родителем стиля `MainKeyboardView.*` (`app/src/main/res/values/themes-lxx-base.xml:28,39`), так что клавиши выглядят так же. `KeyboardView` не `final`, конструктор публичный. `PointerTracker`, `MainKeyboardView`, `KeyboardSwitcher` не используются вообще: состояние настоящей клавиатуры не затрагивается. Не рисуются (сознательно): название языка на пробеле, строка подсказок и панель инструментов, фоновая картинка (фон предпросмотра это цвет `MAIN_BACKGROUND`). Нажатие рисуем сами (см. 2.4).
2. **Подмена значений ползунков без записи в prefs.** `KeyboardView` и сборщик раскладки читают глобальный `Settings.getValues()` (`KeyboardView.java:108,130,188,289`, `ResourceUtils.java:76`, `KeyboardBuilder.kt:69,130`, `KeyboardWrapperView.kt:152`), а `SettingsValues` это `final`-поля, собираемые конструктором из `SharedPreferences`. Решение: (а) конструктору `SettingsValues` передается обертка `OverridePrefs` над настоящими prefs, которая для заданных ключей (ключи ползунков масштаба, ровно те же строки, под которыми диалог пишет по «ОК») возвращает значения ползунков; в настоящие prefs ничего не пишется; (б) полученные `SettingsValues` делаются «текущими» через `Settings.setPreviewValues(...)` **только на время синхронной работы нашего кода** (сборка раскладки и `onDraw` предпросмотра), потом возвращаются прежние. Геттер `Settings.getValues()` возвращает подмененные значения только на главном потоке и только внутри такого окна. Единственное исключение из «не пишет»: `SettingsValues.readUseContactsEnabled` (`SettingsValues.java:405-414`) при включенных контактах без разрешения делает `prefs.edit().putBoolean(PREF_USE_CONTACTS, false).apply()`, и через `OverridePrefs` (делегирует `edit()` настоящим prefs) это попадает в настоящие prefs; безопасно: это тот же побочный эффект, что у настоящей клавиатуры, он однократный (после записи значение false), он лишь один раз дополнительно вызывает слушатель и пересборку предпросмотра, цикла нет. Поэтому настоящая клавиатура и фоновые потоки подмены не видят: после ухода с экрана, при закрытии диалога жестом «назад», по «Отмена» и по любому другому пути ничего возвращать не нужно, а `prefs` и `Settings` настоящей клавиатуры не менялись. Объект `PreviewScope` отвечает за вход и выход из окна (`try/finally`).
3. **Кэш раскладок.** `KeyboardLayoutSet` держит статические кэши `keyboardCache`/`forcibleKeyboardCache`. `KeyboardId` (`KeyboardId.kt:15-37`) содержит ширину, высоту, подтип, цифровой ряд, разделение, одну руку, но не содержит масштабы зазора, нижнего ряда, отступов и шрифтов: чужой кэш вернул бы неверную раскладку. Решение: до и после каждой сборки предпросмотра вызывается публичный `KeyboardLayoutSet.onKeyboardThemeChanged()` (`KeyboardLayoutSet.kt:~223`, чистит `keyboardCache`, `uniqueKeysCache`, кэш парсера и ставит `needsReload` значков). Так предпросмотр не берет чужое и не оставляет свою раскладку настоящей клавиатуре; настоящая клавиатура просто перестроит раскладку при следующем показе. Побочные эффекты, принятые сознательно: (1) очистка кэша также сбрасывает кэш парсера раскладок (`LayoutParser.clearCache`), поэтому при перетаскивании ползунка раскладка разбирается заново до 10 раз в секунду: для рисунка допустимо, плавность на слабом телефоне проверяется в разделе 6; (2) глобальный `KeyboardIconsSet` перезагружается значками с контекстом предпросмотра (`needsReload`), настоящая клавиатура перезагрузит их сама при следующей сборке раскладки; настройки и клавиатура на экране одновременно не видны (окно настроек перекрывает ее), так что подмены значков никто не увидит.
4. **Подтип:** `RichInputMethodSubtype.get(SubtypeSettings.getSelectedSubtype(prefs))` (то же, что делает `RichInputMethodManager.refreshSubtypeCaches`, `RichInputMethodManager.kt:126`); от `LatinIME` не зависит. `RichInputMethodManager.init` вызывается в `App.onCreate` (`latin/App.kt:41`), `Settings.init`, `SubtypeSettings.init`, `FoldableUtils.init` там же, `Settings.loadSettings` в `SettingsActivity.onCreate` (`SettingsActivity.kt:78-81`): все готово до первого показа.
5. **Поле ввода:** фиктивный `EditorInfo` с `inputType = TYPE_CLASS_TEXT` (обычное текстовое поле, показывается голосовая клавиша: `InputAttributes.java:99-106`, `RichInputMethodManager.isShortcutImeReady` всегда true).
6. **Геометрия:** ширина = ширина доступной области Compose в пикселях (для плавающей клавиатуры `min(mFloatingWidth, ширина)`, для режима одной руки `mOneHandedModeScale * ширина`, прижата к стороне `mOneHandedModeGravity`); высота = `ResourceUtils.getKeyboardHeight(res, values)` (учитывает `mKeyboardHeightScale` и цифровой ряд). Размер `View` берется из готовой раскладки (`keyboard.mOccupiedWidth/Height`). Макет `XML` и `KeyboardWrapperView` не нужны: view создается кодом `PreviewKeyboardView(themeContext, null attrs, R.attr.keyboardViewStyle)` в контексте `ContextThemeWrapper(ctx, KeyboardTheme.getKeyboardTheme(ctx).mStyleId)` (как `KeyboardSwitcher.java:144`).
7. **Режим «Сейчас / Ландшафт / Сложен»** (часть e). «Ландшафт»: `SettingsValues` строится с контекстом, у которого `configuration.orientation = LANDSCAPE` (`createConfigurationContext`), конструктор берет флаг `isLandscape` из него (`SettingsValues.java:~187`), и ключи масштаба выбираются автоматически. «Сложен»: добавляется статическое поле `FoldableUtils.previewFolded` (минимальная правка), которое `isFolded` возвращает вместо настоящего значения; оно выставляется тем же окном `PreviewScope`. Ширина предпросмотра всегда равна ширине окна настроек, поэтому «Ландшафт» и «Сложен» показывают раскладку и масштабы этих режимов, но не настоящую ширину экрана (высота считается по формуле портретного экрана): это приближение, оно записано в проверку на телефоне. Кнопка «Сложен» показывается только если `FoldableUtils.isFoldable`.
8. **Нажатия:** своя обработка касания в `PreviewKeyboardView` (поиск клавиши по `key.isOnKey`, `key.onPressed()/onReleased()` и `invalidateKey`), без `PointerTracker`, без таймеров, без долгих нажатий, свайпов, всплывающих клавиш (`PopupKeysPanel`), вибрации, звука и слушателей ввода. Подсказка над клавишей рисуется самим `PreviewKeyboardView` в `onDraw`, если `values.mKeyPreviewPopupOn` и у клавиши есть метка и `hasPreview()`. Голосовая клавиша рисуется как обычная клавиша: никакой микрофон не запускается (в `KeyboardView` кода записи нет).
9. **Закрепленная панель помнит состояние** только в памяти процесса (`KeyboardPreviewState`), в prefs ничего не пишется (новый ключ prefs вызывал бы лишнюю перезагрузку `SettingsValues` через `Settings.onSharedPreferenceChanged`). Экраны: «Внешний вид» (развернута), «Настройки» (свернута). «Раскладка» не берем (меняет символьные раскладки, в рисунке букв не видна), «Цвета» не берем (свой экран без общей `SearchSettingsScreen`). Пока открыт диалог масштаба, панель скрыта (счетчик `KeyboardPreviewState.dialogs`), чтобы не строить два предпросмотра сразу.
10. **Перерисовка:** слушатель `SharedPreferences` (регистрация и снятие в `DisposableEffect`, ссылка на слушатель держится в замыкании: `SharedPreferences` хранит слушатели слабо) и изменения ползунков запускают пересборку в `LaunchedEffect` на главном потоке с ограничением частоты не чаще раза в 100 мс (при непрерывном перетаскивании обновление идет примерно 10 раз в секунду, а не после остановки). Каждый результат сборки получает новый `PreviewKeyboardView` (`key(result)`), потому что `KeyboardView` запоминает цвета и фоны при создании.
11. Строки интерфейса в отдельных файлах `ustno_preview_strings.xml` (по образцу `values/ustno_hide_strings.xml`): английский в `values/`, русский в `values-ru/`.

### 2.2 Прочитать перед работой (номера строк проверены)
- `app/src/main/java/helium314/keyboard/keyboard/KeyboardView.java` (конструктор 102-151, `setKeyboard` 177-200, `onDraw` 239-256).
- `app/src/main/java/helium314/keyboard/latin/settings/Settings.java` (`getValues` 238-240, импорты 9-23), `SettingsValues.java` (конструктор 150-420).
- `app/src/main/java/helium314/keyboard/keyboard/KeyboardLayoutSet.kt` (весь файл), `KeyboardSwitcher.java:140-148,184-188`.
- `app/src/main/java/helium314/keyboard/settings/preferences/KeyboardScalePreference.kt` (весь), `settings/SearchScreen.kt:56-111`.

### 2.3 Как проверено автором спеки
Каждый вызов, тип и ресурс подтвержден чтением кода: `KeyboardElement.ALPHABET` (`KeyboardId.kt:98`), `KeyboardLayoutSet.Builder(Context, EditorInfo?, SettingsValues?)`, `setKeyboardGeometry`, `setSubtype`, `build`, `getKeyboard(KeyboardElement)`, `onKeyboardThemeChanged`, `KeyboardTheme.getKeyboardTheme(Context)` (`@JvmStatic`) и поле `mStyleId` (`@JvmField`), `ResourceUtils.getKeyboardHeight(Resources, SettingsValues)`, `InputAttributes(EditorInfo, boolean, String)`, `SettingsValues(Context, SharedPreferences, Resources, InputAttributes)`, `RichInputMethodSubtype.get`, `SubtypeSettings.getSelectedSubtype`, `Key.isOnKey/onPressed/onReleased/getLabel/getX/getY/getWidth/getHeight/hasPreview/isSpacer`, `Keyboard.getSortedKeys/mOccupiedWidth/mOccupiedHeight`, `Colors.get(ColorType)`, `ColorType.MAIN_BACKGROUND/KEY_PREVIEW_BACKGROUND/KEY_PREVIEW_TEXT`, `R.attr.keyboardViewStyle`, `R.drawable.ic_arrow_left`. Все фрагменты «найти» проверены скриптом: ровно одно вхождение (раздел 4). **Компиляция здесь невозможна (нет Android SDK и kotlinc): код не компилировался и не запускался**, это проверит сборка на GitHub; новые файлы в разделе 4 написаны по прочитанным сигнатурам. Временные проверки лежат в `.build/tmp/t29/` (удалить после чтения, они вне git).

### 2.4 Чего нет в коде и что нельзя использовать
`ELEMENT_ALPHABET` не существует (использовать `KeyboardElement.ALPHABET`). Нельзя вызывать: `MainKeyboardView`, `PointerTracker`, `KeyboardSwitcher.getInstance()`, `LatinIME`, `AccessibilityUtils`, `AudioAndHapticFeedbackManager` в новом коде.

## 3. Файлы
| Файл | Действие |
|---|---|
| `app/src/main/res/values/ustno_preview_strings.xml` | создать (a) |
| `app/src/main/res/values-ru/ustno_preview_strings.xml` | создать (a) |
| `app/src/main/java/helium314/keyboard/latin/settings/Settings.java` | изменить: импорт, `getValues`, `setPreviewValues` (a) |
| `app/src/main/java/helium314/keyboard/latin/utils/FoldableUtils.kt` | изменить: `previewFolded` (a) |
| `app/src/main/java/dev/ustno/keyboard/preview/PreviewMode.kt` | создать (a) |
| `app/src/main/java/dev/ustno/keyboard/preview/PreviewPrefs.kt` | создать (a) |
| `app/src/main/java/dev/ustno/keyboard/preview/PreviewScope.kt` | создать (a) |
| `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreviewBuilder.kt` | создать (a) |
| `app/src/main/java/dev/ustno/keyboard/preview/PreviewKeyboardView.kt` | создать (a) |
| `app/src/test/java/dev/ustno/keyboard/preview/OverridePrefsTest.kt` | создать (a) |
| `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreviewState.kt` | создать (b) |
| `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreview.kt` | создать (b) |
| `app/src/main/java/helium314/keyboard/settings/preferences/KeyboardScalePreference.kt` | заменить целиком (c) |
| `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreviewPanel.kt` | создать (d) |
| `app/src/main/java/helium314/keyboard/settings/SearchScreen.kt` | изменить (d) |
| `app/src/main/java/helium314/keyboard/settings/screens/AppearanceScreen.kt` | изменить (d) |
| `app/src/main/java/helium314/keyboard/settings/screens/PreferencesScreen.kt` | изменить (d) |
| то же `KeyboardScalePreference.kt` и `KeyboardPreviewPanel.kt` | по строке изменить (e) |

Больше ничего не менять. Заголовок `// SPDX-License-Identifier: GPL-3.0-only` во всех новых `.kt`-файлах обязателен.

## 4. Шаги

### Часть a. Основа без интерфейса

#### Шаг 1. Строки (английский)
Создать `app/src/main/res/values/ustno_preview_strings.xml` с содержимым:
```
<?xml version="1.0" encoding="utf-8"?>
<!--
    SPDX-License-Identifier: GPL-3.0-only
-->
<resources
    xmlns:tools="http://schemas.android.com/tools"
    tools:ignore="MissingTranslation">
    <!-- Title of the keyboard preview shown in the settings. Translated to Russian only. -->
    <string name="ustno_preview_title">Keyboard preview</string>
    <!-- Preview state: as the device is now -->
    <string name="ustno_preview_mode_current">Now</string>
    <!-- Preview state: landscape orientation -->
    <string name="ustno_preview_mode_landscape">Landscape</string>
    <!-- Preview state: folded foldable phone -->
    <string name="ustno_preview_mode_folded">Folded</string>
</resources>
```

#### Шаг 2. Строки (русский)
Создать `app/src/main/res/values-ru/ustno_preview_strings.xml`:
```
<?xml version="1.0" encoding="utf-8"?>
<!--
    SPDX-License-Identifier: GPL-3.0-only
-->
<resources>
    <string name="ustno_preview_title">Предпросмотр клавиатуры</string>
    <string name="ustno_preview_mode_current">Сейчас</string>
    <string name="ustno_preview_mode_landscape">Ландшафт</string>
    <string name="ustno_preview_mode_folded">Сложен</string>
</resources>
```

#### Шаг 3. `Settings.java`: импорт
Файл: `app/src/main/java/helium314/keyboard/latin/settings/Settings.java`

Найти (ровно одно вхождение):
```
import android.graphics.drawable.Drawable;
import android.view.ContextThemeWrapper;
```
Заменить на:
```
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.view.ContextThemeWrapper;
```

#### Шаг 4. `Settings.java`: окно подмены значений
Тот же файл.

Найти (ровно одно вхождение):
```
    public static SettingsValues getValues() {
        return sInstance.mSettingsValues;
    }
```
Заменить на:
```
    // Values used only while the keyboard preview of the settings builds or draws (main thread, synchronous).
    // Everybody else, including the real keyboard and background threads, sees the real values.
    private static volatile SettingsValues sPreviewValues;

    public static SettingsValues getValues() {
        final SettingsValues preview = sPreviewValues;
        if (preview != null && Looper.myLooper() == Looper.getMainLooper()) {
            return preview;
        }
        return sInstance.mSettingsValues;
    }

    /** Only for dev.ustno.keyboard.preview.PreviewScope. Returns the previously set values, null clears. */
    @Nullable
    public static SettingsValues setPreviewValues(@Nullable final SettingsValues values) {
        final SettingsValues previous = sPreviewValues;
        sPreviewValues = values;
        return previous;
    }
```

#### Шаг 5. `FoldableUtils.kt`: режим «Сложен»
Файл: `app/src/main/java/helium314/keyboard/latin/utils/FoldableUtils.kt`

Найти (ровно одно вхождение):
```
    var isFolded = false
        private set(value) {
```
Заменить на:
```
    /** Set only by the settings keyboard preview (dev.ustno.keyboard.preview.PreviewScope) while it builds or draws; null otherwise. */
    @Volatile
    var previewFolded: Boolean? = null

    var isFolded = false
        get() = previewFolded ?: field
        private set(value) {
```

#### Шаг 6. `PreviewMode.kt`
Создать `app/src/main/java/dev/ustno/keyboard/preview/PreviewMode.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import helium314.keyboard.latin.R

/** Which state of the device the settings preview shows. A null flag means "as the device is now". */
enum class PreviewMode(val landscape: Boolean?, val folded: Boolean?, val labelRes: Int) {
    CURRENT(null, null, R.string.ustno_preview_mode_current),
    LANDSCAPE(true, null, R.string.ustno_preview_mode_landscape),
    FOLDED(null, true, R.string.ustno_preview_mode_folded),
}
```

#### Шаг 7. `PreviewPrefs.kt`
Создать `app/src/main/java/dev/ustno/keyboard/preview/PreviewPrefs.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.content.SharedPreferences

/**
 * The real preferences with some float values replaced (the sliders of a settings dialog before the user confirms).
 * Everything else, including writing, goes to the real preferences; the preview never writes.
 */
class OverridePrefs(
    private val base: SharedPreferences,
    private val floats: Map<String, Float>,
) : SharedPreferences by base {
    override fun getFloat(key: String?, defValue: Float): Float {
        val override = if (key == null) null else floats[key]
        return override ?: base.getFloat(key, defValue)
    }

    override fun contains(key: String?): Boolean =
        (key != null && floats.containsKey(key)) || base.contains(key)
}
```

#### Шаг 8. `PreviewScope.kt`
Создать `app/src/main/java/dev/ustno/keyboard/preview/PreviewScope.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.FoldableUtils

/**
 * A short window in which Settings.getValues() (main thread only) and FoldableUtils.isFolded give the values of the
 * preview. Use only around synchronous work: enter(), work in try, leave(saved) in finally.
 */
class PreviewScope(private val values: SettingsValues, private val folded: Boolean?) {
    class Saved(val values: SettingsValues?, val folded: Boolean?)

    fun enter(): Saved {
        val saved = Saved(Settings.setPreviewValues(values), FoldableUtils.previewFolded)
        FoldableUtils.previewFolded = folded
        return saved
    }

    fun leave(saved: Saved) {
        Settings.setPreviewValues(saved.values)
        FoldableUtils.previewFolded = saved.folded
    }
}
```

#### Шаг 9. `KeyboardPreviewBuilder.kt`
Создать `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreviewBuilder.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.content.Context
import android.content.res.Configuration
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.inputmethod.EditorInfo
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.RichInputMethodSubtype
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs

/** What the preview needs to show one keyboard: the values it was built with, the layout, the themed context. */
class PreviewResult(
    val values: SettingsValues,
    val keyboard: Keyboard,
    val themeContext: Context,
    val scope: PreviewScope,
)

object KeyboardPreviewBuilder {
    private const val TAG = "KeyboardPreviewBuilder"

    /**
     * Builds the letters layout like the real keyboard would with the preferences of the user, except that the
     * float preferences in [overrides] have the given values. Must be called on the main thread.
     * Returns null if the keyboard cannot be built. Never writes preferences and leaves the real keyboard untouched.
     */
    fun build(activityContext: Context, availableWidthPx: Int, overrides: Map<String, Float>, mode: PreviewMode): PreviewResult? {
        if (availableWidthPx <= 0) return null
        val savedFolded = FoldableUtils.previewFolded
        FoldableUtils.previewFolded = mode.folded
        try {
            val landscape = mode.landscape
            val baseContext = if (landscape == null) activityContext else {
                val config = Configuration(activityContext.resources.configuration)
                config.orientation = if (landscape) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
                activityContext.createConfigurationContext(config)
            }
            val prefs = OverridePrefs(activityContext.prefs(), overrides)
            val editorInfo = EditorInfo()
            editorInfo.inputType = InputType.TYPE_CLASS_TEXT
            val values = SettingsValues(baseContext, prefs, baseContext.resources, InputAttributes(editorInfo, false, baseContext.packageName))
            val themeContext = ContextThemeWrapper(baseContext, KeyboardTheme.getKeyboardTheme(baseContext).mStyleId)
            val scope = PreviewScope(values, mode.folded)
            val saved = scope.enter()
            try {
                // the layout cache does not know about the scale settings: start clean, and leave it clean for the real keyboard
                KeyboardLayoutSet.onKeyboardThemeChanged()
                val height = ResourceUtils.getKeyboardHeight(baseContext.resources, values)
                val subtype = RichInputMethodSubtype.get(SubtypeSettings.getSelectedSubtype(prefs))
                val layoutSet = KeyboardLayoutSet.Builder(themeContext, editorInfo, values)
                    .setKeyboardGeometry(widthFor(values, availableWidthPx), height)
                    .setSubtype(subtype)
                    .build()
                return PreviewResult(values, layoutSet.getKeyboard(KeyboardElement.ALPHABET), themeContext, scope)
            } finally {
                KeyboardLayoutSet.onKeyboardThemeChanged()
                scope.leave(saved)
            }
        } catch (e: Exception) {
            Log.e(TAG, "cannot build the keyboard preview", e)
            return null
        } finally {
            FoldableUtils.previewFolded = savedFolded
        }
    }

    private fun widthFor(values: SettingsValues, available: Int): Int = when {
        values.mIsFloatingKeyboard -> minOf(values.mFloatingWidth, available)
        values.mOneHandedModeEnabled -> (values.mOneHandedModeScale * available).toInt()
        else -> available
    }.coerceAtLeast(1)
}
```

#### Шаг 10. `PreviewKeyboardView.kt`
Создать `app/src/main/java/dev/ustno/keyboard/preview/PreviewKeyboardView.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.SettingsValues

/**
 * Draws a keyboard like the real one, for the settings. It is only a picture: a touch highlights the key under the
 * finger (and shows its magnified label when key popups are on), nothing is typed, nothing vibrates or sounds.
 * It does not use MainKeyboardView, PointerTracker, KeyboardSwitcher or LatinIME, so the real keyboard is not affected.
 * Create it only with [create].
 */
@SuppressLint("ViewConstructor")
class PreviewKeyboardView private constructor(
    context: Context,
    private val scope: PreviewScope,
    private val values: SettingsValues,
) : KeyboardView(context, null, R.attr.keyboardViewStyle) {
    private var pressedKey: Key? = null
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupRect = RectF()

    init {
        // KeyboardView asks for the system window insets, which would add padding inside the settings window
        setFitsSystemWindows(false)
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
    }

    override fun onDraw(canvas: Canvas) {
        val saved = scope.enter()
        try {
            super.onDraw(canvas)
            drawKeyPopup(canvas)
        } finally {
            scope.leave(saved)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val kb = keyboard ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> press(findKey(kb, event.x.toInt(), event.y.toInt()))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> press(null)
        }
        return true
    }

    private fun findKey(kb: Keyboard, x: Int, y: Int): Key? {
        val keyX = x - paddingLeft
        val keyY = y - paddingTop
        return kb.sortedKeys.firstOrNull { !it.isSpacer && it.isOnKey(keyX, keyY) }
    }

    private fun press(key: Key?) {
        if (key === pressedKey) return
        pressedKey?.let {
            it.onReleased()
            invalidateKey(it)
        }
        pressedKey = key
        key?.let {
            it.onPressed()
            invalidateKey(it)
        }
        invalidate() // the magnified label is drawn outside of the key
    }

    // a magnified label above the pressed key, like the key preview popup of the real keyboard
    private fun drawKeyPopup(canvas: Canvas) {
        val key = pressedKey ?: return
        val label = key.label ?: return
        if (!values.mKeyPreviewPopupOn || !key.hasPreview() || key.isSpacer) return
        val popupWidth = key.width * 1.3f
        val popupHeight = key.height * 1.2f
        val left = (key.x + paddingLeft + (key.width - popupWidth) / 2f).coerceIn(0f, (width - popupWidth).coerceAtLeast(0f))
        val top = (key.y + paddingTop - popupHeight).coerceAtLeast(0f)
        popupRect.set(left, top, left + popupWidth, top + popupHeight)
        val colors = values.mColors
        popupPaint.color = colors.get(ColorType.KEY_PREVIEW_BACKGROUND)
        canvas.drawRoundRect(popupRect, popupHeight * 0.2f, popupHeight * 0.2f, popupPaint)
        popupPaint.color = colors.get(ColorType.KEY_PREVIEW_TEXT)
        popupPaint.textAlign = Paint.Align.CENTER
        popupPaint.textSize = popupHeight * 0.5f
        val baseline = popupRect.centerY() - (popupPaint.descent() + popupPaint.ascent()) / 2f
        canvas.drawText(label, popupRect.centerX(), baseline, popupPaint)
    }

    companion object {
        /** Creates the view with the values of [result] and shows its keyboard. Main thread only. */
        fun create(result: PreviewResult): PreviewKeyboardView {
            val saved = result.scope.enter() // KeyboardView reads colors and scales from Settings.getValues() while it is created
            try {
                val view = PreviewKeyboardView(result.themeContext, result.scope, result.values)
                view.setKeyboard(result.keyboard)
                return view
            } finally {
                result.scope.leave(saved)
            }
        }
    }
}
```

#### Шаг 11. Модульный тест `OverridePrefsTest.kt`
Создать `app/src/test/java/dev/ustno/keyboard/preview/OverridePrefsTest.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class OverridePrefsTest {
    private val base: SharedPreferences = mock(SharedPreferences::class.java)

    @Test
    fun overriddenFloatWinsOverTheBase() {
        `when`(base.getFloat("a", 1f)).thenReturn(7f)
        assertEquals(2f, OverridePrefs(base, mapOf("a" to 2f)).getFloat("a", 1f), 0f)
    }

    @Test
    fun otherFloatsComeFromTheBase() {
        `when`(base.getFloat("b", 1f)).thenReturn(7f)
        assertEquals(7f, OverridePrefs(base, mapOf("a" to 2f)).getFloat("b", 1f), 0f)
    }

    @Test
    fun otherTypesComeFromTheBase() {
        `when`(base.getBoolean("flag", false)).thenReturn(true)
        assertTrue(OverridePrefs(base, mapOf("a" to 2f)).getBoolean("flag", false))
    }

    @Test
    fun containsKnowsTheOverrides() {
        `when`(base.contains("x")).thenReturn(false)
        val prefs = OverridePrefs(base, mapOf("a" to 2f))
        assertTrue(prefs.contains("a"))
        assertFalse(prefs.contains("x"))
    }

    @Test
    fun readingNeverOpensAnEditor() {
        val prefs = OverridePrefs(base, mapOf("a" to 2f))
        prefs.getFloat("a", 1f)
        prefs.getFloat("b", 1f)
        verify(base, never()).edit()
    }
}
```

**Критерии части a:** все файлы созданы; `check.sh` даёт `CHECK OK`; в `Settings.java` ровно один `getValues` и один `setPreviewValues`; новый код нигде не упоминает `MainKeyboardView`, `PointerTracker`, `KeyboardSwitcher`, `LatinIME`.

### Часть b. Compose-компонент

#### Шаг 12. `KeyboardPreviewState.kt`
Создать `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreviewState.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** State of the settings keyboard preview, kept in memory only (nothing is written to the preferences). */
object KeyboardPreviewState {
    /** Number of open dialogs which show their own preview; the pinned panel hides while it is above zero. */
    var dialogs by mutableIntStateOf(0)

    /** Shown state of the device, shared by all previews of the settings. */
    var mode by mutableStateOf(PreviewMode.CURRENT)

    private val expanded = mutableStateMapOf<String, Boolean>()

    fun isExpanded(screen: String, default: Boolean): Boolean = expanded[screen] ?: default

    fun setExpanded(screen: String, value: Boolean) {
        expanded[screen] = value
    }
}
```

#### Шаг 13. `KeyboardPreview.kt`
Создать `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreview.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import android.content.SharedPreferences
import android.os.SystemClock
import android.view.Gravity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.delay

/**
 * A picture of the keyboard as it looks with the current settings. [overrides] are float preference values (key to
 * value) which are shown instead of the saved ones, so a dialog can show its sliders before the user confirms.
 * [isDialog] must be true for a preview inside a dialog (the pinned panel hides then).
 */
@Composable
fun KeyboardPreview(
    modifier: Modifier = Modifier,
    overrides: Map<String, Float> = emptyMap(),
    isDialog: Boolean = false,
    showModeSwitcher: Boolean = false,
) {
    val ctx = LocalContext.current
    val prefs = remember(ctx) { ctx.prefs() }
    var prefsVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        // the listener is referenced from onDispose, otherwise SharedPreferences (which holds listeners weakly) may drop it
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> prefsVersion++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    if (isDialog) {
        DisposableEffect(Unit) {
            KeyboardPreviewState.dialogs++
            onDispose { KeyboardPreviewState.dialogs-- }
        }
    }
    val mode = KeyboardPreviewState.mode
    var result by remember { mutableStateOf<PreviewResult?>(null) }
    val lastBuild = remember { longArrayOf(0L) }
    Column(modifier.fillMaxWidth()) {
        if (showModeSwitcher) PreviewModeSwitcher()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val widthPx = constraints.maxWidth
            val overridesSnapshot = overrides.toMap()
            LaunchedEffect(widthPx, overridesSnapshot, mode, prefsVersion) {
                // at most about ten builds per second, also while a slider is dragged
                val wait = 100L - (SystemClock.elapsedRealtime() - lastBuild[0])
                if (result != null && wait > 0) delay(wait)
                result = KeyboardPreviewBuilder.build(ctx, widthPx, overridesSnapshot, mode)
                lastBuild[0] = SystemClock.elapsedRealtime()
            }
            val current = result
            if (current != null) {
                // a new view for every result: KeyboardView keeps colors and backgrounds from its creation
                key(current) {
                    val density = LocalDensity.current
                    val values = current.values
                    val keyboard = current.keyboard
                    Box(
                        Modifier.fillMaxWidth().background(Color(values.mColors.get(ColorType.MAIN_BACKGROUND))),
                        contentAlignment = if (values.mOneHandedModeEnabled && values.mOneHandedModeGravity == Gravity.RIGHT)
                            Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        AndroidView(
                            factory = { PreviewKeyboardView.create(current) },
                            modifier = Modifier.size(
                                with(density) { keyboard.mOccupiedWidth.toDp() },
                                with(density) { keyboard.mOccupiedHeight.toDp() },
                            ),
                            onRelease = { it.deallocateMemory() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewModeSwitcher() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        PreviewMode.entries.forEach { mode ->
            if (mode != PreviewMode.FOLDED || FoldableUtils.isFoldable) {
                val selected = KeyboardPreviewState.mode == mode
                TextButton(onClick = { KeyboardPreviewState.mode = mode }) {
                    Text(
                        text = stringResource(mode.labelRes),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
```
Примечание для шага: `PreviewMode.FOLDED` сохраненный в `KeyboardPreviewState.mode` на нескладном устройстве выбрать нельзя, поэтому он там не появляется.

**Критерии части b:** оба файла созданы; приложение собирается (на GitHub); компонент еще нигде не используется.

### Часть c. Диалог масштаба

#### Шаг 14. Заменить файл целиком
Файл: `app/src/main/java/helium314/keyboard/settings/preferences/KeyboardScalePreference.kt`. Полностью заменить содержимое на (изменения относительно прежнего: общая карта `positions` вместо локальных `sliderPosition`, `KeyboardPreview` над ползунками, прокручивается только область ползунков; заголовок лицензии и `Preview` в конце сохранены):
```
// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.preferences

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.ustno.keyboard.preview.KeyboardPreview
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.settings.WithSmallTitle
import helium314.keyboard.settings.dialogs.ThreeButtonAlertDialog
import helium314.keyboard.latin.utils.previewDark
import androidx.core.content.edit

// actual key for each setting is baseKey with one _true/_false appended per dimension (need to keep order!)
// should dimension checkboxes have any other effect than just showing / hiding sliders?
//  one could argue that e.g. when disabling the split checkbox, then split mode should not affect the setting
@Composable
fun KeyboardScalePreference(
    name: String,
    baseKey: String,
    dimensions: List<String>,
    defaults: Array<Float>,
    range:  ClosedFloatingPointRange<Float>,
    description: (Float) -> String,
    onDone: () -> Unit
) {
    if (defaults.size != 1.shl(dimensions.size))
        throw ArithmeticException("defaults size does not match with dimensions, expected ${1.shl(dimensions.size)}, got ${defaults.size}")
    var showDialog by remember { mutableStateOf(false) }
    Preference(
        name = name,
        onClick = { showDialog = true },
        // no description because it can easily take up too much space
    )
    if (showDialog)
        KeyboardScaleDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(name) },
            baseKey = baseKey,
            onDone = onDone,
            defaultValues = defaults,
            range = range,
            dimensions = dimensions,
            positionString = description
        )
}

// SliderDialog specialized for keyboard scale settings using multiple sliders with same range, each with a different setting and title
@Composable
private fun KeyboardScaleDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    baseKey: String,
    onDone: () -> Unit,
    defaultValues: Array<Float>,
    range: ClosedFloatingPointRange<Float>,
    dimensions: List<String>,
    modifier: Modifier = Modifier,
    positionString: (Float) -> String,
) {
    val (variants, keys) = createVariantsAndKeys(dimensions, baseKey)
    val foldedString = stringResource(R.string.folded) // we want to hide foldable settings for non-foldable phones
    val ctx = LocalContext.current
    var checked by remember { mutableStateOf(dimensions.map { FoldableUtils.isFoldable || !it.contains(foldedString) }) }
    val prefs = ctx.prefs()
    val done = remember { mutableMapOf<String, () -> Unit>() }
    // current slider values by preference key; they reach the preferences only on "OK", the preview shows them at once
    val positions = remember {
        mutableStateMapOf<String, Float>().also { map ->
            keys.forEachIndexed { i, key -> map[key] = prefs.getFloat(key, defaultValues[i]) }
        }
    }

    ThreeButtonAlertDialog(
        onDismissRequest = onDismissRequest,
        onConfirmed = { done.values.forEach { it.invoke() }; onDone() },
        modifier = modifier,
        title = title,
        content = {
            CompositionLocalProvider(
                LocalTextStyle provides MaterialTheme.typography.bodyLarge
            ) {
                val state = rememberScrollState()
                Column {
                    KeyboardPreview(
                        modifier = Modifier.padding(bottom = 8.dp),
                        overrides = positions,
                        isDialog = true,
                        showModeSwitcher = false,
                    )
                    Column(Modifier.weight(1f, fill = false).verticalScroll(state)) {
                        if (dimensions.size > 1) {
                            dimensions.forEachIndexed { i, dimension ->
                                // hide "folded" box for non-foldables
                                if (FoldableUtils.isFoldable || !dimension.contains(foldedString))
                                    DimensionCheckbox(checked[i], dimension) {
                                        checked = checked.mapIndexed { j, c -> if (i == j) it else c }
                                    }
                            }
                        }
                        variants.forEachIndexed { i, variant ->
                            val key = keys[i]
                            val sliderPosition = positions[key] ?: defaultValues[i]
                            if (!done.contains(variant))
                                done[variant] = {
                                    val position = positions[key] ?: defaultValues[i]
                                    if (position == defaultValues[i])
                                        prefs.edit { remove(key) }
                                    else
                                        prefs.edit { putFloat(key, position) }
                                }
                            val forbiddenDimensions = dimensions.filterIndexed { index, _ -> !checked[index] }
                            val visible = variant.split(SPLIT).none { it in forbiddenDimensions }
                            // default animations make the dialog flash (see also DictionaryDialog)
                            AnimatedVisibility(visible, exit = fadeOut(), enter = fadeIn()) {
                                WithSmallTitle(variant.ifEmpty { stringResource(R.string.button_default) }) {
                                    Slider(
                                        value = sliderPosition,
                                        onValueChange = { positions[key] = it },
                                        valueRange = range,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(positionString(sliderPosition))
                                        TextButton({ positions[key] = defaultValues[i] }) { Text(stringResource(R.string.button_default)) }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun DimensionCheckbox(checked: Boolean, dimension: String, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onCheckedChange(it) }
        )
        Text(dimension)
    }
}

private fun createVariantsAndKeys(dimensions: List<String>, baseKey: String): Pair<List<String>, List<String>> {
    val variants = mutableListOf("")
    val keys = mutableListOf(createPrefKeyForBooleanSettings(baseKey, 0, dimensions.size))
    var i = 1
    dimensions.forEach { dimension ->
        variants.toList().forEach { variant ->
            if (variant.isEmpty()) variants.add(dimension)
            else variants.add(variant + SPLIT + dimension)
            keys.add(createPrefKeyForBooleanSettings(baseKey, i, dimensions.size))
            i++
        }
    }
    return variants to keys
}

private const val SPLIT = " / "

@Preview
@Composable
private fun Preview() {
    Theme(previewDark) {
        KeyboardScaleDialog(
            onDismissRequest = { },
            onDone = { },
            positionString = { "${it.toInt()}%"},
            defaultValues = Array(8) { 100f - it % 2 * 50f },
            range = 0f..500f,
            title = { Text("bottom padding scale") },
            dimensions = listOf("landscape", "split", "folded"),
            baseKey = ""
        )
    }
}
```
Перед заменой убедиться, что в прежнем файле первой строкой был `// SPDX-License-Identifier: GPL-3.0-only` (так и есть, строка 1). Если файл в слоте отличается от прочитанного автором (например, строка `Preview` или список импортов), не выдумывать: вернуть БЛОКЕР.

**Критерии части c:** файл заменен; перетаскивание ползунка меняет высоту (и отступы, зазоры) клавиатуры в диалоге; «Отмена», нажатие снаружи и жест «назад» оставляют prefs прежними (диалог пишет только в `onConfirmed`).

### Часть d. Закрепленная панель

#### Шаг 15. `KeyboardPreviewPanel.kt`
Создать `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreviewPanel.kt`:
```
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.preview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R

/**
 * Keyboard preview pinned to the bottom of a settings screen, collapsible. [screen] names the screen for remembering
 * the state (in memory only), [expandedByDefault] is the state before the user has changed it.
 */
@Composable
fun KeyboardPreviewPanel(screen: String, expandedByDefault: Boolean) {
    val bottomInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
    if (KeyboardPreviewState.dialogs > 0) {
        // a dialog shows its own preview; keep the space of the system bar so the list does not jump
        Spacer(Modifier.windowInsetsPadding(bottomInsets))
    } else {
        val expanded = KeyboardPreviewState.isExpanded(screen, expandedByDefault)
        Surface(tonalElevation = 3.dp) {
            Column(Modifier.windowInsetsPadding(bottomInsets)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { KeyboardPreviewState.setExpanded(screen, !expanded) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ustno_preview_title),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_left),
                        contentDescription = null,
                        modifier = Modifier.rotate(if (expanded) -90f else 90f),
                    )
                }
                if (expanded) KeyboardPreview(showModeSwitcher = false)
            }
        }
    }
}
```

#### Шаг 16. `SearchScreen.kt`: импорт
Файл: `app/src/main/java/helium314/keyboard/settings/SearchScreen.kt`

Найти (ровно одно вхождение):
```
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.BackButton
```
Заменить на:
```
import dev.ustno.keyboard.preview.KeyboardPreviewPanel
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.BackButton
```

#### Шаг 17. `SearchScreen.kt`: параметры `SearchSettingsScreen`
Найти (ровно одно вхождение):
```
    settings: List<Any?>,
    content: @Composable (ColumnScope.() -> Unit)? = null // overrides settings if not null
) {
```
Заменить на:
```
    settings: List<Any?>,
    previewScreen: String? = null, // name of the screen, shows the pinned keyboard preview if not null
    previewExpanded: Boolean = false, // whether the pinned keyboard preview is open until the user changes it
    content: @Composable (ColumnScope.() -> Unit)? = null // overrides settings if not null
) {
```
`content` остается ПОСЛЕДНИМ параметром: так хвостовая лямбда в `MainSettingsScreen.kt:48-52`, `DebugScreen.kt:45-57` и `dev/ustno/keyboard/settings/VoiceInputScreen.kt:22-26` по-прежнему привязывается к `content`, эти три файла не меняются (проверено по коду). Остальные восемь вызовов (`ToolbarScreen`, `SecondaryLayoutScreen`, `TextCorrectionScreen`, `AdvancedScreen`, `GestureTypingScreen`, `AboutScreen`, `AppearanceScreen`, `PreferencesScreen`) передают только именованные `onClickBack/title/settings` и без `content`; новые параметры имеют значения по умолчанию, поэтому они компилируются без правок (в шагах 19-20 `previewScreen`/`previewExpanded` передаются по именам). Менять порядок параметров, добавлять новые после `content` или передавать `content` позиционно нельзя.

#### Шаг 18. `SearchScreen.kt`: нижняя панель
Найти (ровно одно вхождение):
```
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                ) { innerPadding ->
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).then(Modifier.padding(innerPadding))
```
Заменить на:
```
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
                    bottomBar = { if (previewScreen != null) KeyboardPreviewPanel(previewScreen, previewExpanded) }
                ) { innerPadding ->
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).then(Modifier.padding(innerPadding))
```

#### Шаг 19. «Внешний вид»
Файл: `app/src/main/java/helium314/keyboard/settings/screens/AppearanceScreen.kt`

Найти (ровно одно вхождение):
```
        title = stringResource(R.string.settings_screen_appearance),
        settings = items
    )
```
Заменить на:
```
        title = stringResource(R.string.settings_screen_appearance),
        settings = items,
        previewScreen = "appearance",
        previewExpanded = true,
    )
```

#### Шаг 20. «Настройки»
Файл: `app/src/main/java/helium314/keyboard/settings/screens/PreferencesScreen.kt`

Найти (ровно одно вхождение):
```
        title = stringResource(R.string.settings_screen_preferences),
        settings = items
    )
```
Заменить на:
```
        title = stringResource(R.string.settings_screen_preferences),
        settings = items,
        previewScreen = "preferences",
        previewExpanded = false,
    )
```

**Критерии части d:** сигнатура `SearchSettingsScreen` имеет `content` последним параметром; ни один вызов вне шагов 19-20 не изменен; на «Внешний вид» внизу панель «Предпросмотр клавиатуры», развернута, видна при прокрутке списка, меняется при переключении настроек на этом экране; на «Настройки» свернута; состояние помнится при переходе на другой экран и обратно (пока приложение не закрыто); при открытом диалоге масштаба панель скрыта; на остальных экранах панели нет.

### Часть e. Переключатель состояния

#### Шаг 21. Включить переключатель в диалоге
Файл: `app/src/main/java/helium314/keyboard/settings/preferences/KeyboardScalePreference.kt`

Найти (ровно одно вхождение):
```
                        showModeSwitcher = false,
```
Заменить на:
```
                        showModeSwitcher = true,
```

#### Шаг 22. Включить переключатель в панели
Файл: `app/src/main/java/dev/ustno/keyboard/preview/KeyboardPreviewPanel.kt`

Найти (ровно одно вхождение):
```
                if (expanded) KeyboardPreview(showModeSwitcher = false)
```
Заменить на:
```
                if (expanded) KeyboardPreview(showModeSwitcher = true)
```

**Критерии части e:** над рисунком кнопки «Сейчас», «Ландшафт» (и «Сложен» только на складном телефоне); выбранная выделена; выбор общий для диалога и панели в течение сеанса; в режиме «Ландшафт» рисунок использует значения ползунков «Альбомный режим».

## 5. Тесты
Шаг 11 (`OverridePrefsTest`) покрывает обертку prefs: подмененное значение, чтение остального из настоящих prefs, `contains`, отсутствие записи. Сборку, тесты и APK выполняет GitHub; здесь они не запускались. Автоматических тестов самого рисунка нет (нужен `Robolectric` с темой клавиатуры): проверка на телефоне.

## 6. Проверка
| Команда | Ожидаемый результат |
|---|---|
| `/workspace/ustno-keyboard/tasks/tools/check.sh <рабочая копия>` | последняя строка начинается с `CHECK OK` |
| `grep -rn "MainKeyboardView\|PointerTracker\|KeyboardSwitcher\|LatinIME" <рабочая копия>/app/src/main/java/dev/ustno/keyboard/preview` | выводит только строки комментария в `PreviewKeyboardView.kt` (три слова в описании класса); в коде вызовов нет |
| `grep -rn "INTERNET" <рабочая копия>/app/src/main/AndroidManifest.xml` | пусто |

Проверка на телефоне после сборки GitHub (проверяет владелец):
1. Настройки, «Внешний вид»: внизу панель «Предпросмотр клавиатуры» развернута, видна клавиатура с теми же цветами, рамками клавиш и значками, что и настоящая; ряд букв, цифровой ряд и подсказки на клавишах соответствуют настройкам.
2. Переключить в «Внешнем виде» тему/рамки клавиш: рисунок меняется сразу. Прокрутить список: панель остается внизу. Свернуть панель, перейти на другой экран и вернуться: состояние помнится.
3. «Масштаб высоты клавиатуры»: диалог показывает клавиатуру над ползунками; тянуть ползунок: высота меняется на ходу (примерно 10 раз в секунду). Нажать «Отмена»: настоящая клавиатура и значение не изменились. Повторить и закрыть жестом «назад»: то же. Повторить с «ОК»: значение сохранено, настоящая клавиатура стала такой же.
4. Нажать на буквы в рисунке: клавиша подсвечивается, над ней появляется увеличенная метка (если «Всплывающая подсказка» включена), ничего не печатается, нет вибрации и звука; голосовая клавиша не включает микрофон.
5. Переключатель «Сейчас / Ландшафт» (на складном и «Сложен»): рисунок меняется в сторону масштабов и отступов этого режима (ширина остается шириной окна, это приближение).
6. Плавность: тянуть ползунок в диалоге масштаба, рисунок обновляется без заметных рывков (допустимо отставание порядка 100 мс).
7. Открыть любое поле ввода в другом приложении сразу после настроек: настоящая клавиатура выглядит и работает как раньше (раскладка пересобирается, это нормально), в поле пароля микрофон выключен.

## 7. Критерии приемки
1. Все файлы раздела 3 созданы или изменены ровно как в шагах; других изменений нет.
2. В новом коде нет `MainKeyboardView`, `PointerTracker`, `KeyboardSwitcher`, `LatinIME`, `AudioAndHapticFeedbackManager`, записи в prefs, логирования текста, звука, вибрации, разрешения на интернет.
3. Значения ползунков доходят до рисунка только через `OverridePrefs` и окно `PreviewScope`; `Settings.setPreviewValues` вызывается только из `PreviewScope` и всегда парой с возвратом в `finally`.
4. `KeyboardLayoutSet.onKeyboardThemeChanged()` вызывается до и после каждой сборки.
5. Диалог пишет в prefs только в `onConfirmed` (как раньше); при «Отмена» и жесте «назад» ничего не записывается и ничего возвращать не надо.
6. Панель на «Внешний вид» развернута, на «Настройки» свернута, скрыта при открытом диалоге; нижняя панель учитывает системную панель (отступ `safeDrawing` снизу).
7. Тексты на русском и английском, заголовки лицензий в новых файлах.
8. `check.sh` даёт `CHECK OK`; в отчете честно написано, что компиляция и тесты здесь не запускались.

## 8. Не делать
- Не создавать `MainKeyboardView`, не вызывать `PointerTracker.*`, `KeyboardSwitcher.getInstance()`, `LatinIME`.
- Не писать в prefs из предпросмотра; не добавлять новые ключи prefs.
- Не добавлять ввод текста, тестовое поле, звук, вибрацию, долгое нажатие, свайпы, всплывающие клавиши, слушатели ввода.
- Не добавлять строку подсказок, панель инструментов, название языка на пробеле, фоновую картинку в предпросмотр.
- Не ставить панель на экраны «Раскладка», «Цвета» и остальные; не менять `MainKeyboardView.java`, `KeyboardView.java`, `KeyboardLayoutSet.kt`.
- Не добавлять зависимости и разрешения; не удалять заголовки лицензий.
- Не вызывать `Settings.setPreviewValues` вне `PreviewScope` и не оставлять значения установленными после возврата из кода.

## 9. Остановиться и вернуть БЛОКЕР, если
- фрагмент «найти» отсутствует или встречается больше одного раза;
- файл `KeyboardScalePreference.kt` в слоте отличается от описанного (шаг 14);
- проверка не проходит после точного выполнения шагов;
- нужно изменить файл, которого нет в разделе 3;
- любой вызов или тип из шагов не найден в коде слота.

## 10. Ответы на замечания критика 2
1. (блокирующее) Параметры `previewScreen`/`previewExpanded` поставлены ДО `content`, `content` остается последним (шаг 17). Проверены все 11 вызовов `SearchSettingsScreen(` по коду: хвостовой лямбдой `content` передают `MainSettingsScreen.kt`, `DebugScreen.kt` (да, тоже, строки 45-57) и `VoiceInputScreen.kt`: они не меняются; остальные без `content`. Список файлов раздела 3 не расширен.
2. `readUseContactsEnabled` пишет в настоящие prefs: описано и обосновано в п.2 раздела 2.1 (однократно, как у настоящей клавиатуры, цикла нет).
3. `KeyboardIconsSet` и 4. `LayoutParser.clearCache`: описаны в п.3 раздела 2.1; пункт про плавность добавлен в раздел 6 (шаг 6).
5. Режим FOLDED: без изменений, как отметил критик.

## 11. Ответы на замечания критика 1
1. Механизм подмены: `OverridePrefs` для конструктора `SettingsValues` и окно `Settings.setPreviewValues` только на время синхронной сборки и `onDraw` на главном потоке; выбор обоснован (глобальный `Settings.getValues()` читают `KeyboardView`, `ResourceUtils`, `KeyboardBuilder`); откат не нужен (prefs не пишутся; окно закрывается в `finally`), закрытие диалога жестом «назад» то же, что «Отмена». Раздел 2.1 п.2.
2. `PointerTracker`: не используется вообще, нажатие рисуется своим `onTouchEvent` в `PreviewKeyboardView` (`key.onPressed/onReleased`, `invalidateKey`). Состояние настоящей клавиатуры не затрагивается, при открытой настоящей клавиатуре безопасно. П.1 и п.8.
3. `showKeyPreview`/`KeyboardSwitcher`: `MainKeyboardView` не берем; подсказка рисуется самим `PreviewKeyboardView` (учитывает `mKeyPreviewPopupOn`), без правки HeliBoard-классов, кроме двух мелких (`Settings.java`, `FoldableUtils.kt`).
4. Подтип: из prefs через `SubtypeSettings` и `RichInputMethodSubtype.get`; `RichInputMethodManager` инициализируется в `App`. Геометрия и режимы: п.6 и п.7 (ландшафт через контекст с ориентацией, сложен через `FoldableUtils.previewFolded`).
5. Имена: `KeyboardElement.ALPHABET`; остальные сверены (раздел 2.3).
6. Создание view: кодом, `PreviewKeyboardView` с `R.attr.keyboardViewStyle` в контексте с темой клавиатуры; макет и `KeyboardWrapperView` не нужны; одна рука реализована шириной и выравниванием по `mOneHandedModeGravity`, разделение делает сама раскладка (`isSplitLayout` в `KeyboardId`). П.6.
7. Кэш: `KeyboardId.equals` (data class) включает ширину, высоту, подтип, цифровой ряд, разделение, одну руку, но не масштабы зазора, нижнего ряда, отступов и шрифтов; решение: `KeyboardLayoutSet.onKeyboardThemeChanged()` до и после сборки. П.3.
8. Устаревшее из постановки не перенесено: ввода текста, тестового поля, вибрации и жестов нет; явно сказано, что отключено (п.8 и раздел 8).
9. Границы: точный список файлов (раздел 3), части a-e с критериями, наблюдаемые критерии приемки. Деление на T29a/b/c не делаем: части идут по порядку и собираются отдельно друг от друга по критериям (каждая оставляет проект собираемым).
10. `initPreview` не нужен: в настройках все инициализировано (`App`, `SettingsActivity`).
11. `AccessibilityUtils` не нужен: `MainKeyboardView` не используется.
12. Голосовая клавиша: рисуется обычной клавишей, в `KeyboardView` нет записи; микрофон не запускается.
13. Освобождение: слушатель prefs в `DisposableEffect`/`onDispose`, `onRelease` у `AndroidView` вызывает `deallocateMemory()`, глобального состояния после ухода с экрана нет; отсрочка через `LaunchedEffect` с ограничением частоты 100 мс.
14. Шаги проверки на телефоне: раздел 6.
