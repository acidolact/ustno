# T8. Настройки по умолчанию ближе к клавиатуре Samsung

## 1. Цель
После чистой установки над буквами виден ряд цифр, у клавиш есть контуры (рамки), а кнопка микрофона стоит на верхней панели сразу, без раскрытия панели инструментов (когда HeliBoard нашел на телефоне голосовой ввод и поле его допускает). Остальные кнопки панели остаются на месте. Меняются только значения по умолчанию: сохраненные пользователем настройки не переписываются.

## 2. Контекст
Рабочая копия: `/workspace/ustno-keyboard/.work/slot2` (ветка `task/T8-defaults`). Все пути к коду ниже от ее корня, все команды выполняются из ее корня.

### Что читать
| Файл | Место | Что там |
|---|---|---|
| `app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt` | строки 52, 148, 179 | значения по умолчанию: контуры клавиш, ряд цифр, закрепленные кнопки |
| `app/src/main/java/helium314/keyboard/latin/utils/ToolbarUtils.kt` | строки 133-142 | списки кнопок панели по умолчанию |
| `app/src/main/java/helium314/keyboard/latin/suggestions/SuggestionStripView.kt` | строки 164-172, 503-507 | показ закрепленных кнопок и скрытие микрофона |
| `app/src/main/java/helium314/keyboard/settings/screens/ColorsScreen.kt` | строки 268-272 | значение `false` для контуров клавиш, записанное прямо в коде |

### Решения автора
1. Микрофон без раскрытия панели: кнопка `VOICE` становится закрепленной по умолчанию (`defaultPinnedToolbarPref`). Режим панели по умолчанию `EXPANDABLE`, в нем закрепленные кнопки стоят справа от подсказок, пока панель свернута. Достаточно значения по умолчанию. В раскрытой панели `VOICE` остается в своем списке (`defaultToolbarPref` не меняется). Остальные кнопки не удаляются и не закрепляются.
2. Условия видимости микрофона не меняются. Он виден только в текстовых полях, когда HeliBoard нашел голосовой ввод (`RichInputMethodManager.isShortcutImeReady`). Он скрыт в полях паролей и адресов почты и там, где приложение само просит убрать микрофон (`app/src/main/java/helium314/keyboard/latin/InputAttributes.java`, строки 58-106). Скрытие действует и на закрепленную кнопку (`updateVoiceKey`).
3. Русская раскладка: ничего не меняется. HeliBoard берет языки системы: пока пользователь не выбрал раскладки сам, `SubtypeSettings.getDefaultEnabledSubtypes` (`app/src/main/java/helium314/keyboard/latin/utils/SubtypeSettings.kt`, строки 219-234) берет для каждого языка системы первую подходящую раскладку. Для русского (в том числе `ru-RU`) это `russian` (`app/src/main/res/xml/method.xml`, строки 955-963). Следствие: если в системе только русский язык, включена только русская раскладка.
4. Смена языка по умолчанию не меняется (в решениях задачи ее нет): долгое нажатие на пробел открывает список, а свайп по пробелу двигает курсор. У Samsung свайп по пробелу меняет язык: это возможная отдельная задача.
5. В `ColorsScreen.kt` при выборе скрытых цветов стоит `getBoolean(..., false)`. С новым значением `true` этот экран расходился бы с клавиатурой, поэтому `false` заменяется на `Defaults.PREF_THEME_KEY_BORDERS`.
6. Перенос старых значений (`AppUpgrade.kt`) не добавляется. Сохраненные настройки не переписываются. Настройка, которую пользователь не менял, после обновления получает новое значение. Отдельный крайний случай: восстановление копии настроек HeliBoard версии 2.0 и старше закрепит микрофон, это допустимо.
7. Разделенная клавиатура и Fold не меняются. Новых настроек, ресурсов и зависимостей нет. `app/build.gradle.kts`, `README.md` и названия приложения не меняются (задача 2).
8. Ожидаемые следствия кода HeliBoard: клавиатура с рядом цифр выше (множитель 1.33, ограничен максимальной высотой для экрана), а цифры по долгому нажатию на верхний ряд букв больше не предлагаются.

### Что проверено заранее
- Фрагменты «найти» из этой спеки применены к копиям файлов во временной папке вне репозитория: каждый встретился ровно один раз, в результате `git diff --no-index --check` не нашел ошибок пробелов, строки не длиннее 140 символов (`.editorconfig`).
- Там же строка закрепленных кнопок смоделирована скриптом на Python по списку `ToolbarKey` из файла: включена только `VOICE`. Это модель, а не запуск Kotlin.
- `check.sh` на рабочей копии до правок завершился строкой `CHECK OK`.
- Компиляция и тесты не запускались: здесь нет Kotlin и Android SDK. Типы и имена в новом коде сверены чтением: `Defaults` (public object), `Constants.Separators.ENTRY` и `KV` (строковые константы Java), `ToolbarKey` и `ToolbarKey.VOICE`, `ToolbarKey.entries`, `Defaults.PREF_TOOLBAR_KEYS`; `Defaults` уже импортирован в `ColorsScreen.kt`; `VOICE` доступен в `ToolbarUtils.kt` через `import helium314.keyboard.latin.utils.ToolbarKey.*`.
- Новый тест обычный JUnit без Robolectric (как `LayoutTest`). То, что инициализация `Defaults` проходит в нем без Android, выведено из чтения кода (при инициализации читаются только поля и константы Android, методы не вызываются) и запуском не проверено.
- Существующие тесты, которые прямо проверяли бы прежние значения, не найдены. `KeyboardParserTest` не зависит от настройки ряда цифр (`KeyboardId` без `settingsValues` берет `false`). `InputTest` строит настоящую клавиатуру и теперь получит 5 рядов с контурами: по расчету размеров нажатия остаются внутри своих клавиш, но тест не запускался.

## 3. Файлы
| Файл | Действие (изменить / создать / удалить) |
|---|---|
| `app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt` | изменить |
| `app/src/main/java/helium314/keyboard/latin/utils/ToolbarUtils.kt` | изменить |
| `app/src/main/java/helium314/keyboard/settings/screens/ColorsScreen.kt` | изменить |
| `app/src/test/java/helium314/keyboard/DefaultSettingsTest.kt` | создать |

## 4. Шаги
### Шаг 1. Включить контуры клавиш по умолчанию
Файл: `app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt`

Найти (ровно одно вхождение):
```
    const val PREF_THEME_KEY_BORDERS = false
```
Заменить на:
```
    const val PREF_THEME_KEY_BORDERS = true
```

### Шаг 2. Включить ряд цифр по умолчанию
Файл: `app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt`

Найти (ровно одно вхождение):
```
    const val PREF_SHOW_NUMBER_ROW = false
```
Заменить на:
```
    const val PREF_SHOW_NUMBER_ROW = true
```

### Шаг 3. Закрепить кнопку микрофона по умолчанию
Файл: `app/src/main/java/helium314/keyboard/latin/utils/ToolbarUtils.kt`

Найти (ровно одно вхождение):
```
val defaultPinnedToolbarPref = entries.filterNot { it == CLOSE_HISTORY }.joinToString(Separators.ENTRY) {
    it.name + Separators.KV + false
}
```
Заменить на:
```
val defaultPinnedToolbarPref = entries.filterNot { it == CLOSE_HISTORY }.joinToString(Separators.ENTRY) {
    // voice input is pinned so that the microphone is reachable without expanding the toolbar
    it.name + Separators.KV + (it == VOICE)
}
```

### Шаг 4. Убрать записанное в коде значение контуров клавиш
Файл: `app/src/main/java/helium314/keyboard/settings/screens/ColorsScreen.kt`

В новом фрагменте две строки вместо одной, потому что одной строкой выходит длиннее 140 символов. Следующую за фрагментом строку, которая начинается с `else`, не менять.

Найти (ровно одно вхождение):
```
            if (prefs.getBoolean(Settings.PREF_THEME_KEY_BORDERS, false)) listOf(KeyboardTheme.COLOR_SPACEBAR_TEXT)
```
Заменить на:
```
            if (prefs.getBoolean(Settings.PREF_THEME_KEY_BORDERS, Defaults.PREF_THEME_KEY_BORDERS))
                listOf(KeyboardTheme.COLOR_SPACEBAR_TEXT)
```

## 5. Тесты
### Шаг 5. Добавить тест значений по умолчанию
Новый файл `app/src/test/java/helium314/keyboard/DefaultSettingsTest.kt`. Его готовое содержимое лежит в `/workspace/ustno-keyboard/tasks/work/T8-defaults/files/DefaultSettingsTest.kt`. Скопировать без изменений. Команда из корня рабочей копии:
```
cp /workspace/ustno-keyboard/tasks/work/T8-defaults/files/DefaultSettingsTest.kt app/src/test/java/helium314/keyboard/DefaultSettingsTest.kt
```

## 6. Проверка
Команды выполняются из корня рабочей копии.

| Команда | Ожидаемый результат |
|---|---|
| `/workspace/ustno-keyboard/tasks/tools/check.sh /workspace/ustno-keyboard/.work/slot2` | последняя строка начинается с `CHECK OK` |
| `cmp /workspace/ustno-keyboard/tasks/work/T8-defaults/files/DefaultSettingsTest.kt app/src/test/java/helium314/keyboard/DefaultSettingsTest.kt` | нет вывода, код выхода 0 |
| `git status --short` | ровно четыре строки: три с `M` (файлы из раздела 3) и одна `??` для `DefaultSettingsTest.kt` |
| `git diff --numstat` | `Defaults.kt`: 2 и 2; `ToolbarUtils.kt`: 2 и 1; `ColorsScreen.kt`: 2 и 1 (новый файл в этом выводе не показывается) |

Проверка на Mac и на телефоне (шаги и ожидаемый результат):
1. На Mac в выгруженной папке задачи выполнить `ANDROID_HOME=/opt/homebrew/share/android-commandlinetools ./gradlew testRunTestsUnitTest assembleDebugNoMinify`. Ожидается `BUILD SUCCESSFUL`, в том числе проходят `DefaultSettingsTest` и `InputTest`.
2. Установить APK из `app/build/outputs/apk/debugNoMinify/`. Чтобы проверить чистую установку, на телефоне в настройках приложений открыть эту клавиатуру и удалить ее данные в разделе памяти (настройки этой тестовой клавиатуры сотрутся). Затем включить клавиатуру и выбрать ее.
3. Убедиться, что установлено и включено «Устно», а голосовой ввод Google и Samsung в списке клавиатур отключен.
4. Открыть заметку и нажать в поле ввода. Ожидается: над буквами ряд цифр от 1 до 0; каждая клавиша на своем фоне, между клавишами видны зазоры.
5. Не нажимая стрелку панели, посмотреть на верхнюю полосу. Ожидается: справа значок микрофона. Если значка нет, закрыть клавиатуру и открыть ее в другом поле: значок должен появиться. Нажатие открывает «Устно».
6. Нажать стрелку слева на верхней полосе. Ожидается: панель раскрылась, в ней, как и раньше, настройки, микрофон, буфер обмена, отмена, повтор и другие кнопки.
7. Нажать в поле пароля (например, на странице входа сайта). Ожидается: значка микрофона нет.
8. В настройках клавиатуры: в разделе «Оформление» включено «Контуры клавиш», в разделе «Настройки» включено «Ряд с цифрами».
9. Если в языках телефона есть русский и английский, долгое нажатие на пробел показывает обе раскладки, русскую и английскую. Выбор русской дает русские буквы.
10. Выключить «Ряд с цифрами», закрыть настройки и снова открыть клавиатуру. Ожидается: ряда цифр нет, и после повторного открытия настроек он остается выключенным.

## 7. Критерии приемки
Команды выполняются из корня рабочей копии.

1. `grep -c "const val PREF_THEME_KEY_BORDERS = true" app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt` выводит `1`.
2. `grep -c "const val PREF_SHOW_NUMBER_ROW = true" app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt` выводит `1`.
3. `grep -cF "it.name + Separators.KV + (it == VOICE)" app/src/main/java/helium314/keyboard/latin/utils/ToolbarUtils.kt` выводит `1`, а список `default` внутри `defaultToolbarPref` в том же файле не изменен.
4. `grep -rn "PREF_THEME_KEY_BORDERS, false" app/src/main/java` ничего не выводит.
5. `cmp` из раздела 6 завершается с кодом 0.
6. `git status --short` показывает только четыре файла из раздела 3, `git diff --numstat` совпадает с разделом 6.
7. `check.sh` из раздела 6 заканчивается строкой, начинающейся с `CHECK OK`.

## 8. Не делать
- Не менять `app/build.gradle.kts`, `README.md`, названия приложения и строки интерфейса.
- Не менять `AppUpgrade.kt`, `Settings.java`, раскладки, `method.xml`, настройки разделенной клавиатуры и Fold.
- Не менять `defaultToolbarPref`, `defaultClipboardToolbarPref` и режим панели `PREF_TOOLBAR_MODE`.
- Не править существующие тесты.
- Не форматировать файлы и не менять переносы строк вне блоков «Заменить на».
- Не выполнять git-команды, меняющие состояние.

## 9. Остановиться и вернуть БЛОКЕР, если
- фрагмент «найти» отсутствует или встречается больше одного раза;
- файл `app/src/test/java/helium314/keyboard/DefaultSettingsTest.kt` уже существует до шага 5;
- проверка не проходит после точного выполнения шагов;
- нужно изменить файл, которого нет в разделе 3.

## 10. Ответы на замечания
Круг 1, замечаний еще нет.
