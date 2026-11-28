# T2. Своя сборка: идентификатор приложения и название

## 1. Цель
Клавиатура получает идентификатор приложения `dev.ustno.keyboard` (у отладочных сборок `dev.ustno.keyboard.debug`) и название «Устно Клавиатура» на русском, `Ustno Keyboard` на остальных языках. Она ставится на телефон рядом с обычным HeliBoard и отличается от него в списке клавиатур и в списке проверки правописания. В начале `README.md` сказано, что это форк HeliBoard 4.2 под GPL-3.0.

## 2. Контекст
Рабочая копия: `/workspace/ustno-keyboard/.work/slot1`. Все пути к коду ниже даны от ее корня. Файлы для копирования лежат в `/workspace/ustno-keyboard/tasks/work/T2-app-id/files/` (дальше «папка files»), структура папок внутри нее повторяет рабочую копию.

### Что зависит от идентификатора (проверено поиском по `app/`)
Для справки: у файлов, которые не меняются, здесь указано только имя. Полные пути изменяемых файлов в разделе 3.

| Место | Что делать |
|---|---|
| `app/build.gradle.kts:13` `applicationId` | менять |
| authority двух провайдеров: `clip_provider.xml` и `gesture_data.xml` в `main`, `debug`, `debugNoMinify` (6 файлов). Прежние значения совпали бы с установленным HeliBoard, и Android отказал бы в установке | менять |
| `app/src/test/java/helium314/keyboard/Shadows.kt:44-45`: тестовый список клавиатур ищется по `context.packageName` (`RichInputMethodManager.kt:265`) | менять |
| `AndroidManifest.xml:113,124`, `ClipboardHistoryEntry.kt:41`, `Share.kt:181`: берут authority из ресурсов | не трогать |
| `JniUtils.java:45`, `GestureDataGathering.kt:189`: берут `BuildConfig.APPLICATION_ID` | не трогать, меняется само |
| `getIdentifier(..., packageName)` в `Settings.kt`, `Settings.java`, `Ktx.kt` | не трогать: у HeliBoard `applicationId` уже отличается от `namespace` |
| имена классов `helium314.keyboard.*` в манифесте, `res/layout`, `res/xml` (`settingsActivity`), `proguard-rules.pro` | не трогать: это пакеты кода, `namespace` не меняется |
| `DictionaryPackConstants.kt:21`, `DictionaryDumpBroadcastReceiver.java:17`, `IntentUtils.kt:11`, действие `UNKNOWN_CLIENT` в манифесте, `EmojiSearchActivity.kt:389` | не трогать, см. решения |

### Решения автора
- Строки действий broadcast и `DictionaryPackConstants.AUTHORITY` оставлены, потому что это не объявляемые приложением authorities и установке рядом они не мешают. `ACTION_SEND_INTENT` оставлен ради совместимости с внешней автоматизацией. Следствие: сигнал «новый словарь» (`...newdict`, приемник открыт для других приложений уже в HeliBoard) от одной из двух клавиатур заставит вторую перечитать свои словари; данные при этом не передаются.
- Название берется из `english_ime_name`. Строка переносится из `donottranslate.xml` в новый `ustno_strings.xml`, потому что теперь у нее есть русский перевод.
- Три названия, содержащие `HeliBoard` примерно на 60 языках (`spell_checker_service_name`, `ime_settings`, `android_spell_checker_settings`), получают новые имена ресурсов `ustno_*` в своих файлах, а ссылки на них (5 строк кода) переключаются. Так все языки получают новое название, а файлы переводов HeliBoard не меняются. Старые строки остаются неиспользуемыми, их не удалять.
- Названия на русском не склоняются: «Устно Клавиатура: настройки».
- Остальные упоминания HeliBoard в тексте интерфейса (экран сбора данных о жестах, ссылки на wiki, тема письма) оставлены: они говорят об исходном проекте.
- Имя файла APK (`HeliBoard_4.2-...apk`), версия, значок, `namespace`, пакеты кода не меняются.
- Раздел в `README.md` на английском, как весь файл. Ссылка в нем та же, что `Links.GITHUB` в `Constants.kt`; тест `XLinkTest.readmeLinks` проверяет ее по сети.
- Размер: файлов 21, больше ориентира в 5, потому что правки механические (около 30 измененных строк в существующих файлах и 5 новых небольших файлов) и дают один проверяемый результат. Деление не помогает: одна только смена идентификатора требует 8 файлов, иначе установка рядом или тесты сломаны.

### Что проверено заранее
- Каждый фрагмент «найти» встречается в файле ровно один раз; шаги применены скриптом к копии файлов во временной папке.
- На результате: все XML в `app/src` разбираются; разрешения на интернет нет; в одном наборе исходников и языке нет двух ресурсов с одним именем; команды из раздела 6 дают ожидаемый вывод (кроме `git status` и `check.sh`, которым нужна сама рабочая копия).
- В тесте использованы только вызовы и классы, которые уже есть в коде (`ApplicationProvider` и `RobolectricTestRunner` из `XLinkTest.kt`, `createConfigurationContext` и `setLocale` из `RunInLocale.kt`).
- **Не проверено:** компиляция, выполнение тестов (в том числе нового и порядок их запуска), сборка APK, ответ ссылки по сети, вид на телефоне. Проходят ли тесты на нетронутом HeliBoard, пока неизвестно (задача 1).

## 3. Файлы
| Файл | Действие (изменить / создать / удалить) |
|---|---|
| `app/build.gradle.kts` | изменить |
| `app/src/main/res/values/clip_provider.xml` | изменить |
| `app/src/main/res/values/gesture_data.xml` | изменить |
| `app/src/debug/res/values/clip_provider.xml` | изменить |
| `app/src/debug/res/values/gesture_data.xml` | изменить |
| `app/src/debugNoMinify/res/values/clip_provider.xml` | изменить |
| `app/src/debugNoMinify/res/values/gesture_data.xml` | изменить |
| `app/src/test/java/helium314/keyboard/Shadows.kt` | изменить |
| `app/src/main/res/values/donottranslate.xml` | изменить |
| `app/src/main/res/values/ustno_strings.xml` | создать |
| `app/src/main/res/values-ru/ustno_strings.xml` | создать |
| `app/src/debug/res/values/strings.xml` | изменить |
| `app/src/debugNoMinify/res/values/strings.xml` | изменить |
| `app/src/debug/res/values-ru/strings.xml` | создать |
| `app/src/debugNoMinify/res/values-ru/strings.xml` | создать |
| `app/src/main/AndroidManifest.xml` | изменить |
| `app/src/main/res/xml/spellchecker.xml` | изменить |
| `app/src/main/java/helium314/keyboard/settings/SettingsActivity.kt` | изменить |
| `app/src/main/java/helium314/keyboard/settings/screens/MainSettingsScreen.kt` | изменить |
| `README.md` | изменить |
| `app/src/test/java/helium314/keyboard/XUstnoIdentityTest.kt` | создать |

## 4. Шаги
Отступы во фрагментах сохранять точно: это пробелы.

### Шаг 1. Идентификатор приложения
Файл: `app/build.gradle.kts`

Найти (ровно одно вхождение):
```
        applicationId = "helium314.keyboard"
```
Заменить на:
```
        applicationId = "dev.ustno.keyboard"
```

### Шаг 2. Authority буфера обмена, основная сборка
Файл: `app/src/main/res/values/clip_provider.xml`

Найти (ровно одно вхождение):
```
    <string name="clipboard_provider_authority" translatable="false">helium314.keyboard.clipprovider</string>
```
Заменить на:
```
    <string name="clipboard_provider_authority" translatable="false">dev.ustno.keyboard.clipprovider</string>
```

### Шаг 3. Authority данных о жестах, основная сборка
Файл: `app/src/main/res/values/gesture_data.xml`

Найти (ровно одно вхождение):
```
    <string name="gesture_data_provider_authority" translatable="false">helium314.keyboard.provider</string>
```
Заменить на:
```
    <string name="gesture_data_provider_authority" translatable="false">dev.ustno.keyboard.provider</string>
```

### Шаг 4. Authority буфера обмена, `debug`
Файл: `app/src/debug/res/values/clip_provider.xml`

Найти (ровно одно вхождение):
```
    <string name="clipboard_provider_authority" translatable="false">helium314.keyboard.debug.clipprovider</string>
```
Заменить на:
```
    <string name="clipboard_provider_authority" translatable="false">dev.ustno.keyboard.debug.clipprovider</string>
```

### Шаг 5. Authority данных о жестах, `debug`
Файл: `app/src/debug/res/values/gesture_data.xml`

Найти (ровно одно вхождение):
```
    <string name="gesture_data_provider_authority" translatable="false">helium314.keyboard.debug.provider</string>
```
Заменить на:
```
    <string name="gesture_data_provider_authority" translatable="false">dev.ustno.keyboard.debug.provider</string>
```

### Шаг 6. Authority буфера обмена, `debugNoMinify`
Файл: `app/src/debugNoMinify/res/values/clip_provider.xml`

Найти (ровно одно вхождение):
```
    <string name="clipboard_provider_authority" translatable="false">helium314.keyboard.debug.clipprovider</string>
```
Заменить на:
```
    <string name="clipboard_provider_authority" translatable="false">dev.ustno.keyboard.debug.clipprovider</string>
```

### Шаг 7. Authority данных о жестах, `debugNoMinify`
Файл: `app/src/debugNoMinify/res/values/gesture_data.xml`

Найти (ровно одно вхождение):
```
    <string name="gesture_data_provider_authority" translatable="false">helium314.keyboard.debug.provider</string>
```
Заменить на:
```
    <string name="gesture_data_provider_authority" translatable="false">dev.ustno.keyboard.debug.provider</string>
```

### Шаг 8. Идентификатор в тестовом списке клавиатур
Файл: `app/src/test/java/helium314/keyboard/Shadows.kt`

Найти (ровно одно вхождение):
```
            InputMethodInfo("helium314.keyboard.debug", "LatinIME", "HeliBoard debug", null)
        else InputMethodInfo("helium314.keyboard", "LatinIME", "HeliBoard", null),
```
Заменить на:
```
            InputMethodInfo("dev.ustno.keyboard.debug", "LatinIME", "Ustno Keyboard debug", null)
        else InputMethodInfo("dev.ustno.keyboard", "LatinIME", "Ustno Keyboard", null),
```

### Шаг 9. Убрать прежнее определение названия
Файл: `app/src/main/res/values/donottranslate.xml`

Найти (ровно одно вхождение):
```
    <string name="english_ime_name" translatable="false">HeliBoard</string>
```
Заменить на:
```
    <!-- english_ime_name is defined in ustno_strings.xml, because this fork translates it -->
```

### Шаг 10. Названия на английском (язык по умолчанию)
Создать файл `app/src/main/res/values/ustno_strings.xml` копированием:
```
cp /workspace/ustno-keyboard/tasks/work/T2-app-id/files/app/src/main/res/values/ustno_strings.xml /workspace/ustno-keyboard/.work/slot1/app/src/main/res/values/ustno_strings.xml
```

### Шаг 11. Названия на русском
Создать файл `app/src/main/res/values-ru/ustno_strings.xml` копированием:
```
cp /workspace/ustno-keyboard/tasks/work/T2-app-id/files/app/src/main/res/values-ru/ustno_strings.xml /workspace/ustno-keyboard/.work/slot1/app/src/main/res/values-ru/ustno_strings.xml
```

### Шаг 12. Названия сборки `debug`
Файл: `app/src/debug/res/values/strings.xml`

Найти (ровно одно вхождение):
```
    <string name="english_ime_name" translatable="false">HeliBoard debug</string>
    <string name="spell_checker_service_name" translatable="false">HeliBoard debug Spell Checker</string>
    <string name="ime_settings" translatable="false">HeliBoard debug Settings</string>
```
Заменить на:
```
    <string name="english_ime_name">Ustno Keyboard debug</string>
    <string name="ustno_spell_checker_service_name">Ustno Keyboard debug Spell Checker</string>
    <string name="ustno_ime_settings">Ustno Keyboard debug Settings</string>
    <string name="ustno_spell_checker_settings">Ustno Keyboard debug Spell Checker Settings</string>
```

### Шаг 13. Названия сборки `debugNoMinify`
Файл: `app/src/debugNoMinify/res/values/strings.xml`

Найти (ровно одно вхождение):
```
    <string name="english_ime_name" translatable="false">HeliBoard debug</string>
    <string name="spell_checker_service_name" translatable="false">HeliBoard debug Spell Checker</string>
    <string name="ime_settings" translatable="false">HeliBoard debug Settings</string>
```
Заменить на:
```
    <string name="english_ime_name">Ustno Keyboard debug</string>
    <string name="ustno_spell_checker_service_name">Ustno Keyboard debug Spell Checker</string>
    <string name="ustno_ime_settings">Ustno Keyboard debug Settings</string>
    <string name="ustno_spell_checker_settings">Ustno Keyboard debug Spell Checker Settings</string>
```

### Шаг 14. Русские названия сборки `debug`
Создать файл `app/src/debug/res/values-ru/strings.xml` копированием:
```
mkdir -p /workspace/ustno-keyboard/.work/slot1/app/src/debug/res/values-ru && cp /workspace/ustno-keyboard/tasks/work/T2-app-id/files/app/src/debug/res/values-ru/strings.xml /workspace/ustno-keyboard/.work/slot1/app/src/debug/res/values-ru/strings.xml
```

### Шаг 15. Русские названия сборки `debugNoMinify`
Создать файл `app/src/debugNoMinify/res/values-ru/strings.xml` копированием:
```
mkdir -p /workspace/ustno-keyboard/.work/slot1/app/src/debugNoMinify/res/values-ru && cp /workspace/ustno-keyboard/tasks/work/T2-app-id/files/app/src/debugNoMinify/res/values-ru/strings.xml /workspace/ustno-keyboard/.work/slot1/app/src/debugNoMinify/res/values-ru/strings.xml
```

### Шаг 16. Название службы проверки правописания в манифесте
Файл: `app/src/main/AndroidManifest.xml`

Найти (ровно одно вхождение):
```
        <service android:name=".spellcheck.AndroidSpellCheckerService"
                 android:label="@string/spell_checker_service_name"
```
Заменить на:
```
        <service android:name=".spellcheck.AndroidSpellCheckerService"
                 android:label="@string/ustno_spell_checker_service_name"
```

### Шаг 17. Название экрана настроек проверки правописания в манифесте
Файл: `app/src/main/AndroidManifest.xml`

Найти (ровно одно вхождение):
```
        <activity android:name=".spellcheck.SpellCheckerSettingsActivity"
                android:theme="@style/platformActivityTheme"
                android:label="@string/spell_checker_service_name"
```
Заменить на:
```
        <activity android:name=".spellcheck.SpellCheckerSettingsActivity"
                android:theme="@style/platformActivityTheme"
                android:label="@string/ustno_spell_checker_service_name"
```

### Шаг 18. Название в описании службы проверки правописания
Файл: `app/src/main/res/xml/spellchecker.xml`

Найти (ровно одно вхождение):
```
        android:label="@string/spell_checker_service_name"
```
Заменить на:
```
        android:label="@string/ustno_spell_checker_service_name"
```

### Шаг 19. Заголовок настроек проверки правописания
Файл: `app/src/main/java/helium314/keyboard/settings/SettingsActivity.kt`

Найти (ровно одно вхождение):
```
                                    title = { Text(stringResource(R.string.android_spell_checker_settings)) },
```
Заменить на:
```
                                    title = { Text(stringResource(R.string.ustno_spell_checker_settings)) },
```

### Шаг 20. Заголовок главного экрана настроек
Файл: `app/src/main/java/helium314/keyboard/settings/screens/MainSettingsScreen.kt`

Найти (ровно одно вхождение):
```
        title = stringResource(R.string.ime_settings),
```
Заменить на:
```
        title = stringResource(R.string.ustno_ime_settings),
```

### Шаг 21. Раздел об авторстве в README
Файл: `README.md`

Найти (ровно одно вхождение, это начало файла):
```
# HeliBoard
HeliBoard is a privacy-conscious and customizable open-source keyboard, based on AOSP / OpenBoard.
```
Заменить на:
```
# Ustno Keyboard
Ustno Keyboard is a fork of [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.2.
It is distributed under the GNU General Public License v3.0 (GPL-3.0), see [LICENSE](LICENSE).
It uses its own application id, `dev.ustno.keyboard`, and installs next to HeliBoard.
The rest of this file is the original HeliBoard README.

# HeliBoard
HeliBoard is a privacy-conscious and customizable open-source keyboard, based on AOSP / OpenBoard.
```

## 5. Тесты
### Шаг 22. Тест идентификатора, authority и названия
Создать файл `app/src/test/java/helium314/keyboard/XUstnoIdentityTest.kt` копированием:
```
cp /workspace/ustno-keyboard/tasks/work/T2-app-id/files/app/src/test/java/helium314/keyboard/XUstnoIdentityTest.kt /workspace/ustno-keyboard/.work/slot1/app/src/test/java/helium314/keyboard/XUstnoIdentityTest.kt
```
Здесь тесты не запускаются: их запускает владелец на Mac.

## 6. Проверка
Все команды выполнять из корня рабочей копии: сначала `cd /workspace/ustno-keyboard/.work/slot1`.

Команда 1. Ожидается: последняя строка начинается с `CHECK OK`.
```
/workspace/ustno-keyboard/tasks/tools/check.sh /workspace/ustno-keyboard/.work/slot1
```
Команда 2. Ожидается: пустой вывод.
```
grep -rnE 'helium314\.keyboard(\.debug)?\.(clipprovider|provider)|applicationId = "helium314' app/src app/build.gradle.kts
```
Команда 3. Ожидается: пустой вывод.
```
grep -rnE '"helium314\.keyboard(\.debug)?"' app/build.gradle.kts app/src/test
```
Команда 4. Ожидается: `6`.
```
grep -rnE '_provider_authority" translatable="false">dev\.ustno\.keyboard(\.debug)?\.(clipprovider|provider)<' app/src | wc -l
```
Команда 5. Ожидается: пустой вывод.
```
grep -rnE '@string/spell_checker_service_name|R\.string\.(ime_settings|android_spell_checker_settings)\b' app/src
```
Команда 6. Ожидается: `6`.
```
grep -rn '<string name="english_ime_name"' app/src | wc -l
```
Команда 7. Ожидается: `18`.
```
grep -rn '<string name="ustno_' app/src | wc -l
```
Команда 8. Ожидается: ровно 5 строк, каждая начинается с `same`.
```
for f in $(cd /workspace/ustno-keyboard/tasks/work/T2-app-id/files && find app -type f); do cmp "$f" "/workspace/ustno-keyboard/tasks/work/T2-app-id/files/$f" && echo "same $f"; done
```
Команда 9. Ожидается: ровно 21 строка (16 начинаются с ` M`, 5 начинаются с `??`), пути совпадают с таблицей раздела 3.
```
git status --porcelain --untracked-files=all
```

Проверка на Mac и на телефоне (шаги и ожидаемый результат):
1. В выгруженной папке задачи: `ANDROID_HOME=/opt/homebrew/share/android-commandlinetools ./gradlew testRunTestsUnitTest assembleDebugNoMinify` → `BUILD SUCCESSFUL`. Нужен интернет: часть тестов HeliBoard проверяет ссылки. Если ошибка, прислать весь лог.
2. Появился файл `app/build/outputs/apk/debugNoMinify/HeliBoard_4.2-debugNoMinify.apk` (имя файла прежнее, это ожидаемо).
3. На телефоне уже должен стоять обычный HeliBoard (например, APK из задачи 1). Установить новый APK → установка проходит без сообщения о конфликте, HeliBoard остается на месте.
4. В списке приложений появилась «Устно Клавиатура debug» со значком HeliBoard, отдельно от прежней клавиатуры.
5. Открыть ее → мастер настройки называет «Устно Клавиатура debug»; включить ее и выбрать по шагам мастера.
6. Настройки телефона → список клавиатур: две разные записи, прежняя HeliBoard и «Устно Клавиатура debug».
7. В любом поле ввода переключиться на новую клавиатуру и набрать текст → текст вводится.
8. Заголовок главного экрана настроек клавиатуры: «Устно Клавиатура debug: настройки».
9. Настройки телефона → выбор службы проверки правописания (найти поиском по настройкам): есть пункт «Устно Клавиатура debug: проверка правописания», отдельный от пункта HeliBoard.

## 7. Критерии приемки
1. В `app/build.gradle.kts` стоит `applicationId = "dev.ustno.keyboard"`; строки `applicationIdSuffix = ".debug"` (две) и `namespace = "helium314.keyboard.latin"` не изменены (`git diff app/build.gradle.kts` показывает одну измененную строку).
2. Шесть authority начинаются с `dev.ustno.keyboard` (у `debug` и `debugNoMinify` с `dev.ustno.keyboard.debug`): команды 2 и 4 раздела 6.
3. В `Shadows.kt` указаны `dev.ustno.keyboard.debug` и `dev.ustno.keyboard`: команда 3 пуста, `git diff` файла показывает две измененные строки.
4. `english_ime_name`: `Ustno Keyboard` в `main/res/values`, «Устно Клавиатура» в `main/res/values-ru`, те же с ` debug` в `debug` и `debugNoMinify` (`values` и `values-ru`); в `donottranslate.xml` этой строки нет (команда 6).
5. Три строки `ustno_*` есть во всех шести местах, а ссылки на прежние названия в манифесте, `spellchecker.xml` и двух файлах Kotlin заменены: команды 5 и 7.
6. Новые файлы совпадают с папкой files: команда 8.
7. `README.md` начинается с `# Ustno Keyboard`, называет HeliBoard 4.2, GPL-3.0 и ссылку `https://github.com/HeliBorg/HeliBoard`; `git diff README.md` содержит только добавленные строки.
8. Изменены только файлы раздела 3 (команда 9); `Defaults.kt`, файлы `LICENSE*`, значки и файлы переводов `strings.xml` в `app/src/main/res` не изменены.
9. `check.sh` проходит (команда 1). Разрешение на интернет не добавлено.

## 8. Не делать
- Не менять `namespace`, пакеты и имена классов `helium314.keyboard.*`, пути папок с кодом.
- Не менять `Defaults.kt` (его меняет T8).
- Не менять `DictionaryPackConstants.kt`, `DictionaryDumpBroadcastReceiver.java`, `IntentUtils.kt`, `EmojiSearchActivity.kt`.
- Не менять файлы `app/src/main/res/values*/strings.xml`, значки, `LICENSE*`, остальной `README.md`, имя файла APK и версию.
- Не заменять `helium314` или `HeliBoard` поиском по всему проекту.
- Не добавлять зависимости и разрешения, не запускать gradle, не выполнять git-команды, меняющие состояние.
- Не менять ничего в `tasks/`, кроме своего `report-N.md`.

## 9. Остановиться и вернуть БЛОКЕР, если
- фрагмент «найти» отсутствует или встречается больше одного раза;
- файл, который шаг велит создать, уже существует;
- проверка не проходит после точного выполнения шагов;
- нужно изменить файл, которого нет в разделе 3.

## 10. Ответы на замечания
Первый круг, замечаний нет.
