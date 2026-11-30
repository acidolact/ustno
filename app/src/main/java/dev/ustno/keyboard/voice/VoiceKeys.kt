// SPDX-License-Identifier: GPL-3.0-only
package dev.ustno.keyboard.voice

import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import dev.ustno.keyboard.space.SpaceHaptics
import dev.ustno.keyboard.space.SpaceKeyActions
import dev.ustno.keyboard.space.SpaceKeyGesture
import dev.ustno.keyboard.space.SpaceKeyListener
import dev.ustno.keyboard.space.SpaceKeySettings
import helium314.keyboard.accessibility.KeyCodeDescriptionMapper
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardActionListener
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.keyboard.internal.keyboard_parser.LocaleKeyboardInfos
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.LanguageOnSpacebarUtils
import java.util.Locale

/**
 * The keys of the voice keyboard which depend on the keyboard of the letters: the space bar, the enter key
 * and the label of the key leading to the letters. All of them act through the same code as the keys of the
 * letters. Main thread only.
 */
internal class VoiceKeys(
    private val ime: LatinIME,
    view: VoiceKeyboardView,
    private val colors: Colors,
    schedule: Schedule,
) {
    private val letters: TextView = view.findViewById(R.id.ustno_voice_keyboard_letters)
    private val space: TextView = view.findViewById(R.id.ustno_voice_keyboard_space)
    private val enter: View = view.findViewById(R.id.ustno_voice_keyboard_enter)
    private val enterIcon: ImageView = view.findViewById(R.id.ustno_voice_keyboard_enter_icon)
    private val enterLabel: TextView = view.findViewById(R.id.ustno_voice_keyboard_enter_label)

    private val spaceBackground = keyBackground(space, colors, ColorType.SPACE_BAR_BACKGROUND)
    private val spaceMovingBackground = keyBackground(space, colors, ColorType.ACTION_KEY_BACKGROUND)

    /** What the enter key of the letters sends in the current field. */
    private var enterCode = Constants.CODE_ENTER
    private var locale: Locale? = null

    private val listener: KeyboardActionListener get() = ime.mKeyboardActionListener

    private val spaceActions = object : SpaceKeyActions {
        override fun settings(): SpaceKeySettings {
            val values = Settings.getValues()
            val horizontal = values.mSpaceSwipeHorizontal
            val vertical = values.mSpaceSwipeVertical
            return SpaceKeySettings(
                holdMovesCursor = values.mSpaceHoldMovesCursor,
                holdPicksInputMethod = values.mSpaceForLangChange,
                horizontalMovesCursor = horizontal == KeyboardActionListener.SwipeAction.MOVE_CURSOR,
                horizontalSwitchesLanguage = horizontal == KeyboardActionListener.SwipeAction.SWITCH_LANGUAGE,
                verticalMovesCursor = vertical == KeyboardActionListener.SwipeAction.MOVE_CURSOR,
                swipes = horizontal != KeyboardActionListener.SwipeAction.NONE
                    || vertical != KeyboardActionListener.SwipeAction.NONE,
                longPressMs = values.mKeyLongpressTimeout.toLong(),
            )
        }

        // the feedback was given when the finger went down
        override fun tap() = send(Constants.CODE_SPACE, HapticEvent.NO_HAPTICS)

        override fun cursorMode(active: Boolean) {
            space.background = if (active) spaceMovingBackground else spaceBackground
            space.setTextColor(colors.get(if (active) ColorType.ACTION_KEY_ICON else ColorType.SPACE_BAR_TEXT))
            if (active) SpaceHaptics.cursorMode(space)
        }

        override fun moveCursor(steps: Int) = listener.onSpaceCursorMove(steps)

        // only asked while the horizontal swipe is set to switch the language, which this then does
        override fun slideLanguage(steps: Int) = listener.onHorizontalSpaceSwipe(steps)

        override fun endSwipe() = listener.onEndSpaceSwipe()

        override fun pickInputMethod(): Boolean {
            listener.onLongPressKey(Constants.CODE_SPACE)
            return listener.onCustomRequest(KeyboardActionListener.CustomAction.SHOW_INPUT_METHOD_PICKER)
        }
    }

    private val spaceGesture = SpaceKeyGesture(
        (STEP_DP * view.resources.displayMetrics.density).toInt(), schedule, spaceActions,
    )

    init {
        space.background = spaceBackground
        space.setTextColor(colors.get(ColorType.SPACE_BAR_TEXT))
        space.setOnTouchListener(SpaceKeyListener(spaceGesture) {
            ime.hapticAndAudioFeedback(Constants.CODE_SPACE, 0, HapticEvent.KEY_PRESS)
        })
        // only reached through accessibility services, touches are taken by the listener above
        space.setOnClickListener {
            ime.hapticAndAudioFeedback(Constants.CODE_SPACE, 0, HapticEvent.KEY_PRESS)
            spaceActions.tap()
        }
        enter.background = keyBackground(enter, colors, ColorType.ACTION_KEY_BACKGROUND)
        colors.setColor(enterIcon, ColorType.ACTION_KEY_ICON)
        enterLabel.setTextColor(colors.get(ColorType.ACTION_KEY_ICON))
        enter.setOnClickListener { send(enterCode, HapticEvent.KEY_PRESS) }
    }

    /** Takes over language and field from [keyboard], the one the letters have at the moment. */
    fun show(keyboard: Keyboard) {
        showLanguage(keyboard)
        showEnter(keyboard)
    }

    /** Ends a gesture on the space bar without typing. */
    fun release() = spaceGesture.cancel()

    private fun showLanguage(keyboard: Keyboard) {
        val subtype = keyboard.mId.subtype
        val name = Settings.getValues().mSpaceBarText.ifEmpty {
            val format = LanguageOnSpacebarUtils.getLanguageOnSpacebarFormatType(subtype)
            if (format == LanguageOnSpacebarUtils.FORMAT_TYPE_FULL_LOCALE) subtype.fullDisplayName
            else subtype.middleDisplayName
        }
        if (space.text.toString() != name) {
            space.text = name
            space.contentDescription = "${space.context.getString(R.string.spoken_description_space)}, $name"
        }
        if (subtype.locale != locale) {
            locale = subtype.locale
            // the label of the key which leads from the symbols to the letters
            letters.text = LocaleKeyboardInfos.getOrCreate(letters.context, subtype.locale).labelAlphabet
        }
    }

    private fun showEnter(keyboard: Keyboard) {
        val key = keyboard.getKey(Constants.CODE_ENTER) ?: keyboard.getKey(KeyCode.SHIFT_ENTER)
        enterCode = key?.code ?: Constants.CODE_ENTER
        // some fields name their action, and some icon styles have no picture for one
        val label = key?.label
        enterLabel.text = label.orEmpty()
        enterLabel.isVisible = label != null
        enterIcon.isVisible = label == null
        if (label == null) enterIcon.setImageDrawable(icon(keyboard, key?.iconName))
        // the mapper only knows the plain enter code, anything else breaks the line
        enter.contentDescription = key?.takeIf { it.code == Constants.CODE_ENTER }?.let {
            KeyCodeDescriptionMapper.instance.getDescriptionForKey(enter.context, keyboard, it, false)
        } ?: enter.context.getString(R.string.spoken_description_return)
    }

    // a drawable of its own: the one of the keyboard is shared and gets bounds and colors there
    private fun icon(keyboard: Keyboard, name: String?): Drawable? =
        keyboard.mIconsSet.getNewDrawable(name ?: KeyboardIconsSet.NAME_ENTER_KEY, enterIcon.context)

    /** Types [code] the way a key of the letters does. */
    private fun send(code: Int, haptics: HapticEvent) {
        listener.onPressKey(code, 0, 1, haptics)
        listener.onCodeInput(code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        listener.onReleaseKey(code, false)
    }

    private companion object {
        /** The way of the finger for one step of a swipe, as on the space bar of the letters. */
        const val STEP_DP = 10
    }
}

/** The look of a key of the theme, pressed state included. */
internal fun keyBackground(view: View, colors: Colors, color: ColorType): Drawable =
    GradientDrawable().apply {
        setColor(Color.WHITE) // the color filters of the theme need white
        cornerRadius = view.resources.getDimension(R.dimen.ustno_voice_keyboard_key_corner)
    }.also { colors.setColor(it, color) }
