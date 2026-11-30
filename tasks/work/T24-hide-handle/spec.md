# T24. Ручка скрытия над клавиатурой

Владелец выбрал вариант Д макета `mockup/hide-button.html`: тонкая полоска сверху, нажать или потянуть вниз. Полный путь без критики (решение оркестратора: спека содержит весь код; владелец просил Haiku и экономию токенов).

Рабочая копия: `/workspace/ustno-keyboard/.work/slot3` (ветка уже выбрана). Все пути ниже от нее. В ней уже есть незакоммиченное изменение T23 (`Defaults.kt`, `XUstnoKeyboardDefaultsTest.kt`): не трогать. Git не запускать. Делать только перечисленное, код брать дословно. Ничего другого не читать, кроме мест правок.

## 1. Новый файл `app/src/main/java/dev/ustno/keyboard/hide/HideHandleView.kt`
```kotlin
// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.hide

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.graphics.ColorUtils
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import kotlin.math.abs

/** The thin bar above the keyboard: a tap or a drag downwards hides the keyboard. */
class HideHandleView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    override fun onDraw(canvas: Canvas) {
        val halfWidth = resources.getDimension(R.dimen.ustno_hide_handle_pill_width) / 2
        val halfHeight = resources.getDimension(R.dimen.ustno_hide_handle_pill_height) / 2
        val x = width / 2f
        val y = height / 2f
        canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight, halfHeight, halfHeight, paint)
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called below
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_UP ->
                if (hides(event.x - downX, event.y - downY, slop)) performClick()
        }
        return true
    }

    companion object {
        /** Whether a touch which moved by [dx] and [dy] is a tap or a drag downwards. */
        fun hides(dx: Float, dy: Float, slop: Int): Boolean {
            val tap = abs(dx) <= slop && abs(dy) <= slop
            val down = dy > slop && dy >= abs(dx)
            return tap || down
        }

        /** Connects the handle of a newly created [inputView]. */
        @JvmStatic
        fun attach(inputView: View, hide: Runnable) {
            val handle = inputView.findViewById<HideHandleView>(R.id.ustno_hide_handle) ?: return
            val colors = Settings.getValues().mColors
            colors.setBackground(handle, ColorType.STRIP_BACKGROUND)
            handle.paint.color = ColorUtils.setAlphaComponent(colors.get(ColorType.SUGGESTION_TYPED_WORD), 110)
            handle.setOnClickListener {
                AudioAndHapticFeedbackManager.getInstance()
                    .performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, handle, HapticEvent.KEY_PRESS)
                hide.run()
            }
            handle.invalidate()
        }

        /** Height the handle takes above the keyboard right now. */
        @JvmStatic
        fun shownHeight(inputView: View): Int {
            val handle = inputView.findViewById<View>(R.id.ustno_hide_handle) ?: return 0
            return if (handle.isShown) handle.height else 0
        }
    }
}
```

## 2. Новые ресурсы
`app/src/main/res/values/ustno_hide_dimens.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<!--
    SPDX-License-Identifier: GPL-3.0-only
-->
<resources>
    <dimen name="ustno_hide_handle_height">18dp</dimen>
    <dimen name="ustno_hide_handle_pill_width">44dp</dimen>
    <dimen name="ustno_hide_handle_pill_height">5dp</dimen>
</resources>
```
`app/src/main/res/values/ustno_hide_strings.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<!--
    SPDX-License-Identifier: GPL-3.0-only
-->
<resources
    xmlns:tools="http://schemas.android.com/tools"
    tools:ignore="MissingTranslation">
    <!-- Accessibility label of the bar which hides the keyboard. Translated to Russian only. -->
    <string name="ustno_hide_keyboard">Hide keyboard</string>
</resources>
```
`app/src/main/res/values-ru/ustno_hide_strings.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<!--
    SPDX-License-Identifier: GPL-3.0-only
-->
<resources>
    <string name="ustno_hide_keyboard">Скрыть клавиатуру</string>
</resources>
```

## 3. `app/src/main/res/layout/main_keyboard_frame.xml`
Вставить прямо перед `<include android:id="@+id/strip_container" ...>`:
```xml
    <dev.ustno.keyboard.hide.HideHandleView
        android:id="@+id/ustno_hide_handle"
        android:layout_width="match_parent"
        android:layout_height="@dimen/ustno_hide_handle_height"
        android:clickable="true"
        android:focusable="true"
        android:contentDescription="@string/ustno_hide_keyboard"
        android:soundEffectsEnabled="false"
        style="?attr/suggestionStripViewStyle" />

```

## 4. `app/src/main/java/helium314/keyboard/latin/LatinIME.java`
- Импорт рядом с `import dev.ustno.keyboard.voice.VoiceInput;`, перед ним: `import dev.ustno.keyboard.hide.HideHandleView;`
- В `setInputView` после `mVoiceInput.attach(view);`:
```java
        HideHandleView.attach(view, () -> requestHideSelf(0));
```
- В `onComputeInsets` строку `int visibleTopY = inputHeight - visibleKeyboardView.getHeight() - stripHeight;` заменить на:
```java
        int visibleTopY = inputHeight - visibleKeyboardView.getHeight() - stripHeight
                - HideHandleView.shownHeight(mInputView);
```

## 5. `app/src/main/java/helium314/keyboard/latin/utils/FloatingKeyboardUtils.kt`
Строку `extraHeight = getSuggestionStripHeight(view.resources) + getFloatingHandleHeight(view.resources)` заменить на:
```kotlin
        extraHeight = getSuggestionStripHeight(view.resources) + getFloatingHandleHeight(view.resources) +
            view.resources.getDimension(R.dimen.ustno_hide_handle_height)
```

## 6. Новый файл `app/src/test/java/helium314/keyboard/XUstnoHideHandleTest.kt`
```kotlin
// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import dev.ustno.keyboard.hide.HideHandleView
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class XUstnoHideHandleTest { // X prefix for the same reason as in XLinkTest
    private fun hides(dx: Float, dy: Float) = HideHandleView.hides(dx, dy, 10)

    @Test fun aTapHides() {
        assertTrue(hides(0f, 0f))
        assertTrue(hides(-10f, 10f))
    }

    @Test fun aDragDownwardsHides() {
        assertTrue(hides(0f, 40f))
        assertTrue(hides(30f, 40f))
    }

    @Test fun otherDragsDoNothing() {
        assertFalse(hides(0f, -40f))
        assertFalse(hides(40f, 0f))
        assertFalse(hides(40f, 20f))
    }
}
```

## Проверка
`/workspace/ustno-keyboard/tasks/tools/check.sh /workspace/ustno-keyboard/.work/slot3` → `CHECK OK`. Компиляции здесь нет. Отчет: первая строка `ВЕРДИКТ: СДЕЛАНО` или `ВЕРДИКТ: БЛОКЕР: …`, далее не больше 5 строк. Отчет вернуть в ответе, файлы отчета не создавать.
