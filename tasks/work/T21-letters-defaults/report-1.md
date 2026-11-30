ВЕРДИКТ: СДЕЛАНО

T21, копия `/workspace/ustno-keyboard/.work/slot1`, ничего не закоммичено. Не компилировалось: вызовы и ресурсы проверены только чтением кода.

## 1. Низкая голосовая клавиатура убрана
- Удалены `voice/{VoiceKeyboardController,VoiceKeyboardGeometry,VoiceKeyboardState,VoiceKeyboardView,VoiceKeys,KeyRepeater}.kt`, `space/{SpaceKeyGesture,SpaceKeyListener}.kt` (жесты только ее пробела), разметка, значок, строки, два размера, четыре их теста. `Schedule` переехал в `voice/Schedule.kt`.
- К виду `main` дословно: `LatinIME.java`, `KeyboardSwitcher.java`, `main_keyboard_frame.xml`, `suggestions_strip.xml`, `ustno_voice_strip.xml`, `ustno_voice_dimens.xml`, `ustno_voice_strings.xml` (ru/en), `VoiceInputScreen.kt`, `HoldToTalkListener.kt`.
- `VoiceInput.kt`: как в `main` плюс пульс, двойная вибрация, толчок. `PushToTalkButton.kt`: убран `circleSize`, свечение на полосе рассчитано так же, как раньше.
- Сохранены жесты пробела T19, вибрация и свечение, правила диктовки, исправление разделения.

## 2. Значения по умолчанию (явный выбор не переписывается)
- Вибрация клавиш включена.
- Разделение: `foldable && !folded` (`Defaults.kt`, `Settings.readSplitKeyboardEnabled`, `AppearanceScreen.kt`: переключатели, подпись и видимость ширины промежутка берут то же значение). Складной определяется `FoldableUtils.isFoldable` (системная `display_features` или датчик шарнира), экран выбирается по `isFolded`. На обычном телефоне все четыре положения выключены.
- Высота 0.63 во всех четырех положениях, пределы 30–150%, ползунок покажет 63%.

## 3. Enter шире на 35%
- `functional_keys.json` и `_khipro`: 0.15 -> 0.2025, место отдает пробел (0.50 -> 0.4475). `_tablet`: 0.1 -> 0.135, место берется у букв того же ряда или боковых отступов (в русской раскладке буквы этого ряда уже примерно на 4%).
- Разделенный режим: HeliBoard сужал там Enter до 1.1 обычной клавиши; предел и порог "пробел занимает половину ряда" поправлены (`KeyboardBuilder.kt`, новый `layout/WideEnter.kt`), иначе Enter стал бы уже прежнего.
- Меняются и символьные страницы и D-pad (тот же набор). Цифровая, телефонная, нижние ряды эмодзи и буфера не тронуты.

## Ограничения и риски (по коду)
- Планшетная раскладка с 12 буквами в ряду Enter (украинская расширенная и подобные): HeliBoard сжимает весь ряд, Enter шире только примерно на 11%. Русская и английская: ровно 35%.
- Свои функциональные раскладки пользователя не меняются.
- Высота 63%: сложенный или обычный телефон в ландшафте дает около 120dp на 5 рядов (клавиши около 20dp), попадать трудно; кнопки режима одной руки там встают впритык. В портрете около 170dp: всплывающие символы того же малого роста, в эмодзи и буфере меньше рядов. Падений по коду не видно.
- Кто раньше вручную выставил 100%, получит 63%: HeliBoard не хранит значение, равное прежнему умолчанию. Остальные выбранные значения останутся.
- Раскрытый Flip тоже считается складным и получит разделение.
- HeliBoard перечитывает настройки при новом поле или смене ориентации, а состояние шарнира может прийти после смены конфигурации. После складывания в том же поле разделение может остаться от другого экрана до смены поля. Раньше при выключенном умолчании это не было заметно; не исправлял.

## Проверки
`check.sh`: `CHECK OK (пропущено: компиляция Kotlin, тесты, сборка APK)`. Поиск ссылок на удаленное в `app/src` и `proguard-rules.pro`: нет.
Тесты написаны, не запускались: `XUstnoKeyboardDefaultsTest`, `layout/WideEnterTest`; в `DefaultSettingsTest` добавлена вибрация. Ширины собранной клавиатуры тестом не проверяются (только файлы раскладок и расчет для разделения).

## git status --short (сокращено, пути от app/src/)
```
 M main/assets/layouts/functional/{functional_keys,functional_keys_khipro,functional_keys_tablet}.json
 M main/java/dev/ustno/keyboard/{settings/VoiceInputScreen,space/SpaceHaptics,space/SpaceHold,voice/HoldToTalkListener,voice/PushToTalkButton,voice/VoiceInput}.kt
 D main/java/dev/ustno/keyboard/space/{SpaceKeyGesture,SpaceKeyListener}.kt
 D main/java/dev/ustno/keyboard/voice/{KeyRepeater,VoiceKeyboardController,VoiceKeyboardGeometry,VoiceKeyboardState,VoiceKeyboardView,VoiceKeys}.kt
 M main/java/helium314/keyboard/{keyboard/KeyboardSwitcher.java,keyboard/internal/KeyboardBuilder.kt,latin/LatinIME.java}
 M main/java/helium314/keyboard/{latin/settings/Defaults.kt,latin/settings/Settings.java,settings/screens/AppearanceScreen.kt}
 M main/res/{layout/main_keyboard_frame,layout/suggestions_strip,layout/ustno_voice_strip,values/ustno_voice_dimens,values/ustno_voice_strings,values-ru/ustno_voice_strings}.xml
 D main/res/{drawable/ustno_ic_voice_keyboard,layout/ustno_voice_keyboard,values/ustno_voice_keyboard_strings,values-ru/ustno_voice_keyboard_strings}.xml
 D test/java/dev/ustno/keyboard/{space/SpaceKeyGestureTest,voice/KeyRepeaterTest,voice/VoiceKeyboardGeometryTest,voice/VoiceKeyboardStateTest}.kt
 M test/java/helium314/keyboard/DefaultSettingsTest.kt
?? main/java/dev/ustno/keyboard/layout/  main/java/dev/ustno/keyboard/voice/Schedule.kt
?? test/java/dev/ustno/keyboard/layout/  test/java/helium314/keyboard/XUstnoKeyboardDefaultsTest.kt
```

## Проверить на телефоне (шаг: ожидаемое)
Для умолчаний лучше чистая установка или очищенные данные: выбранное раньше сохраняется.
1. Открыть заметку: сразу буквы; на полосе только круглая кнопка прежнего размера, значка волн нет; в настройках голосового ввода нет переключателя голосовой клавиатуры.
2. Удержать кнопку, сказать фразу: толчок, слабый пульс, свечение, в конце двойная вибрация, текст вставлен.
3. Печатать: клавиши вибрируют. Пробел: удержание двигает курсор, свайп меняет язык.
4. Настройки, внешний вид: высота 63% во всех положениях; клавиатура низкая в портрете и ландшафте.
5. Раскрытый Fold, портрет и ландшафт: разделена, переключатели "по умолчанию" и "ландшафт" включены, оба "сложено" выключены. Сложенный и обычный телефон: не разделена. Настройки, открытые на внешнем экране, показывают то же.
6. Сложить и разложить, не закрывая клавиатуру, затем сменить поле: разделение соответствует экрану; назвать, если до смены поля оно было чужим.
7. Enter на буквах и символах (сложенный, раскрытый, разделенный, с клавишами языка и эмодзи): примерно на треть шире; пробел и соседи не налезают; цифровая клавиатура без изменений.
8. Всплывающие символы, эмодзи, буфер, режим одной руки, особенно в ландшафте внешнего экрана: помещаются и нажимаются.
