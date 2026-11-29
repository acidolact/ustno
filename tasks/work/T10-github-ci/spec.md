# T10. Пайплайны GitHub: сборка, тесты и APK

## 1. Цель
После отправки ветки `main`, `task/**` или `check/**` на GitHub там сами выполняются проверка разрешения на интернет, тесты, сборка и подпись APK и поиск секретов. Готовый APK клавиатуры скачивается со страницы запуска и ставится на телефон. С постоянным ключом из секретов репозитория новые сборки ставятся поверх прежних.

## 2. Контекст

Рабочая копия: `/workspace/ustno-keyboard/.work/slot1`. Все пути к коду ниже от ее корня. Готовые новые файлы лежат в `/workspace/ustno-keyboard/tasks/work/T10-github-ci/files/`: их **копируют командой `cp`**, содержимое не набирают и не меняют.

### Что есть сейчас
- `.github/workflows/build-debug-apk.yml` и `build-test-auto.yml`: пайплайны HeliBoard (действия по тегам, запуск вручную и по pull request). Удаляются.
- `gradle.properties`: три строки, свойства `android.onlyEnableUnitTestForTheTestedBuildType` нет.
- `app/build.gradle.kts`: `compileSdk = 37`, `ndkVersion = "28.0.13004108"` (строка 86), тип сборки `debugNoMinify` подписывается отладочным ключом машины, `debuggable`.
- `app/src/test/resources/robolectric.properties`: `sdk=36`.
- `app/src/test/java/helium314/keyboard/XLinkTest.kt`: тесты `readmeLinks`, `layoutsLinks`, `layoutsLinksInternal`, `otherLinks` ходят на чужие сайты и в сборке `runTests` **не отключены**; `BuildConfig` уже импортирован. Все запросы идут через `checkLink`.
- `gradlew` в git с режимом `100755`, `chmod` не нужен.

### Почему меняются два файла кода (без этого первый запуск упадет)
1. AGP 9 по умолчанию создает тесты только для проверяемого типа сборки, поэтому задачи `testRunTestsUnitTest` при AGP 9.1.1 нет. Умолчание названо в [заметках AGP 9.0](https://developer.android.com/build/releases/agp-9-0-0-release-notes). Ошибку `Task 'testRunTestsUnitTest' not found` и ее исправление этим свойством (ключом `-P`) описывает [чужой форк HeliBoard](https://github.com/jloutsch/HeliBoard/pull/4).
2. Тесты на SDK 36 требуют JDK 21: [заметки Robolectric 4.16](https://github.com/robolectric/robolectric/releases/tag/robolectric-4.16). На JDK 17 тесты не идут.
3. `https://roccobot.github.io/HeliBoard-RLM/` (есть в `README.md` и `layouts.md`) отвечает 404 (проверено `curl` 2026-11-29), значит `readmeLinks` и `layoutsLinks` падают.

### Решения автора
- Решено: свойство AGP записать в `gradle.properties`, а не передавать ключом, потому что тогда команда `testRunTestsUnitTest` работает и вне пайплайна.
- Решено: тесты идут на Java 21, APK собирается на Java 17 (решение постановки о JDK 17 сохранено там, где оно выполнимо).
- Решено: проверку внешних ссылок в сборке `runTests` отключить одной строкой в `checkLink`, потому что сборка открывает слияние, а чужие сайты от нас не зависят. Так HeliBoard уже поступает с `knownDictionaries`. Остальные тесты не меняются.
- Решено: действия закреплены по тем же SHA, что в образце UwUMail, хотя есть новые версии. SHA сверены с тегами источника (`git ls-remote`): checkout v5.1.0, setup-java v5.2.0, gradle/actions v6.3.0, upload-artifact v4.6.2, download-artifact v4.3.0. Версия и SHA-256 архива gitleaks 8.30.1 совпадают с официальным списком контрольных сумм.
- Решено: триггера `pull_request` нет, потому что список запусков в постановке его не содержит. Из `secret-scan.yml` убрана ветка для pull request.
- Решено: у `secret-scan.yml` нет `concurrency`, как в образце: отмененный запуск оставил бы свои коммиты непроверенными.
- Решено: `paths-ignore` (`docs/**`, `tasks/**`, `mockup/**`, `README.md`, `CONTRIBUTING.md`) у CI и Android, чтобы коммиты задач в `main` не запускали сборку. У поиска секретов его нет.
- Решено: итоговый объединенный манифест проверяется по собранному APK (`aapt2 dump permissions`), а не по промежуточным файлам Gradle, пути которых зависят от версии AGP. Проверка не проходит, если `aapt2` ничего не вывел.
- Решено: версию NDK пайплайн читает из `app/build.gradle.kts`. На образах GitHub 28.0.13004108 не установлен ([Ubuntu 26.04](https://github.com/actions/runner-images/blob/main/images/ubuntu/Ubuntu2604-Readme.md): 27.3, 29, 30), поэтому есть шаг установки через `sdkmanager`.
- Решено: один ключ из секретов для всех веток. Задан только один из двух секретов: ошибка, а не молчаливая временная подпись.
- Решено: на 8 файлов задачу не делить: четыре копируются готовыми, два удаляются, две правки в 1 и 2 строки; половина пайплайна проверяемого результата не дает.

### Отличия от образца UwUMail
- Запуск также на `task/**` и `check/**`; нет тегов и `pull_request`; свой список `paths-ignore`.
- Gradle без pnpm и Rust; Java 21 для тестов и 17 для APK (в образце 21).
- Нет релизного ключа, проверки сертификата, вычисления версии, эмулятора и магазинов.
- Секреты `USTNO_ANDROID_CI_KEYSTORE_BASE64` и `USTNO_ANDROID_CI_KEYSTORE_PASSWORD`; сводка запуска называет вид подписи и отпечаток сертификата.
- `zipalign -P 16` вместо `-p 4`: [документация](https://developer.android.com/tools/zipalign) называет `-p` устаревшим. Прежнюю подпись `apksigner` заменяет (по умолчанию чужие подписи не сохраняются, проверено по исходнику apksig).
- Отчеты тестов при падении: `if-no-files-found: warn` (при ошибке компиляции отчетов нет). У APK `error`.

### Что проверено заранее здесь
- Три пайплайна разобраны **упрощенным самодельным разбором** подмножества YAML (полноценного YAML-парсера здесь нет), все блоки `run` прошли `bash -n`.
- Блоки `run` выполнены через `bash -e` (так GitHub запускает их по умолчанию) с заглушками `sdkmanager`, `aapt2`, `zipalign`, `apksigner`, `gitleaks` и настоящим `keytool` (JDK 17): чистый манифест и APK проходят; разрешение на интернет (в том числе `uses-permission-sdk-23`), пустой вывод и сбой `aapt2`, ноль или два APK роняют шаг; временная и постоянная подпись проходят; один секрет, неверный пароль и испорченный base64 роняют шаг; файл ключа удаляется; пароль в вывод не попал. Шаг установки gitleaks не выполнялся (он скачивает программу).
- Команды создания ключа и вывода отпечатка из `docs` выполнены здесь на временном ключе (без macOS-команд `pbcopy` и `base64 -i`).
- `gradle-wrapper.jar` и `distributionSha256Sum` совпадают с официальными суммами Gradle 9.7.1.
- Названия входов действий сверены с их `action.yml` по закрепленным SHA (`cache-provider: basic` есть).
- `check.sh` на копии до изменений: `CHECK OK`.

### Не проверено (покажет только первый запуск на GitHub)
- Компиляция, тесты и сборка APK: AGP 9.1.1, `compileSdk 37`, установка NDK, память `-Xmx1024m`, образ `ubuntu-latest` (сейчас [Ubuntu 26.04](https://github.com/actions/runner-images/blob/main/README.md)).
- `upload-artifact` v4.6.2 и `download-artifact` v4.3.0 объявляют Node 20, а с 2026-09-23 раннеры выполняют их на [Node 24](https://github.blog/changelog/2026-09-23-node-20-is-no-longer-available-in-github-actions/): ожидается предупреждение. Если шаг падает, новая задача поднимает версии (upload-artifact v7.0.2 `cf430e030ddbb5b0abf93d22962f4752f3646cd9`, download-artifact v8.0.2 `9000827ccba6bdab643e8b6fd33ac0654aef8333`).
- Настоящие `apksigner`, `zipalign`, `aapt2`; кеш `setup-gradle`; проверка wrapper.
- gitleaks на истории репозитория: ложные срабатывания на файлах HeliBoard возможны, запустить его здесь нечем.

### Для оркестратора и владельца (имплементатор этого не делает)
- Команда из PROCESS.md до слияния T10 не выполнится (нет задачи тестов), а тестам нужен JDK 21, а не 17. Это касается и ждущих сборки T2 и T8.
- Пайплайны запускаются из файлов отправленной ветки: ветки T2, T8 и `check/**` получат их только после вливания в них `main` с T10.
- Репозиторий мелкий (shallow). Git по умолчанию отклоняет такие push (`receive.shallowUpdate`); как отправить репозиторий на GitHub, какой он видимости (в нем есть `tasks/`) и скачивать ли историю, решает владелец. В эту задачу это не входит.
- APK типа `debugNoMinify` отладочный (`debuggable`): с подключенного по adb компьютера данные клавиатуры доступны. Так задано постановкой; другой тип сборки это отдельная задача.

## 3. Файлы
| Файл | Действие (изменить / создать / удалить) |
|---|---|
| `.github/workflows/ci.yml` | создать |
| `.github/workflows/android.yml` | создать |
| `.github/workflows/secret-scan.yml` | создать |
| `.github/workflows/build-debug-apk.yml` | удалить |
| `.github/workflows/build-test-auto.yml` | удалить |
| `gradle.properties` | изменить |
| `app/src/test/java/helium314/keyboard/XLinkTest.kt` | изменить |
| `docs/github-build.md` | создать |

## 4. Шаги

### Шаг 1. Создать `ci.yml`
```
cp /workspace/ustno-keyboard/tasks/work/T10-github-ci/files/ci.yml /workspace/ustno-keyboard/.work/slot1/.github/workflows/ci.yml
```

### Шаг 2. Создать `android.yml`
```
cp /workspace/ustno-keyboard/tasks/work/T10-github-ci/files/android.yml /workspace/ustno-keyboard/.work/slot1/.github/workflows/android.yml
```

### Шаг 3. Создать `secret-scan.yml`
```
cp /workspace/ustno-keyboard/tasks/work/T10-github-ci/files/secret-scan.yml /workspace/ustno-keyboard/.work/slot1/.github/workflows/secret-scan.yml
```

### Шаг 4. Удалить первый прежний пайплайн
```
rm /workspace/ustno-keyboard/.work/slot1/.github/workflows/build-debug-apk.yml
```

### Шаг 5. Удалить второй прежний пайплайн
```
rm /workspace/ustno-keyboard/.work/slot1/.github/workflows/build-test-auto.yml
```

### Шаг 6. Вернуть задачу тестов `testRunTestsUnitTest`
Файл: `gradle.properties`

Найти (ровно одно вхождение):
```
org.gradle.jvmargs=-Xmx1024m
```
Заменить на (после последней строки остается перевод строки):
```
org.gradle.jvmargs=-Xmx1024m
# AGP 9 creates unit tests for the tested build type only; CI runs testRunTestsUnitTest
android.onlyEnableUnitTestForTheTestedBuildType=false
```

### Шаг 7. Не проверять внешние ссылки в сборке `runTests`
Файл: `app/src/test/java/helium314/keyboard/XLinkTest.kt`

Найти (ровно одно вхождение):
```
    private fun checkLink(link: String) {
        if (link.contains("wiki/"))
```
Заменить на:
```
    private fun checkLink(link: String) {
        if (BuildConfig.BUILD_TYPE == "runTests") return // other sites must not fail the CI build
        if (link.contains("wiki/"))
```

### Шаг 8. Создать инструкцию
```
cp /workspace/ustno-keyboard/tasks/work/T10-github-ci/files/github-build.md /workspace/ustno-keyboard/.work/slot1/docs/github-build.md
```

## 5. Тесты
Новых тестов нет: изменения это файлы пайплайнов и настройка запуска существующих тестов. Проверки из раздела 6.

## 6. Проверка
Все команды, кроме первой, выполняются из `/workspace/ustno-keyboard/.work/slot1`. Здесь пайплайны не запускаются и Gradle не вызывается: `./gradlew` не выполнять.

| № | Команда | Ожидаемый результат |
|---|---|---|
| 1 | `/workspace/ustno-keyboard/tasks/tools/check.sh /workspace/ustno-keyboard/.work/slot1` | последняя строка начинается с `CHECK OK` |
| 2 | `for f in ci.yml android.yml secret-scan.yml; do cmp /workspace/ustno-keyboard/tasks/work/T10-github-ci/files/$f .github/workflows/$f && echo "same $f"; done` | три строки `same ...` |
| 3 | `cmp /workspace/ustno-keyboard/tasks/work/T10-github-ci/files/github-build.md docs/github-build.md && echo same` | `same` |
| 4 | `ls .github/workflows` | ровно `android.yml`, `ci.yml`, `secret-scan.yml` |
| 5 | `git status --short` | ровно 8 строк: ` D` у двух прежних пайплайнов; ` M` у `app/src/test/java/helium314/keyboard/XLinkTest.kt` и `gradle.properties`; `??` у трех новых пайплайнов и `docs/github-build.md` |
| 6 | `git diff --numstat -- gradle.properties app/src/test/java/helium314/keyboard/XLinkTest.kt` | `1 0` для `XLinkTest.kt`, `2 0` для `gradle.properties` |
| 7 | команда под таблицей | `0` (код возврата 1 здесь нормален) |
| 8 | `grep -rn "pull_request" .github/workflows` | пустой вывод |
| 9 | `grep -rn "secrets\." .github/workflows` | ровно две строки, обе в `android.yml`: `KEYSTORE:` и `KEYSTORE_PASSWORD:` |
| 10 | `grep -rnE "[[:space:]]+$" .github/workflows docs/github-build.md` | пустой вывод |

Команда проверки 7:
```
grep -rhE "uses:" .github/workflows | grep -vcE "uses: [^ ]+@[0-9a-f]{40} # v[0-9]+\.[0-9]+\.[0-9]+$"
```

Проверка на GitHub (после того как владелец разрешит и создаст репозиторий):
1. Отправить ветку `task/T10-github-ci`. Во вкладке Actions появляются запуски CI, Android и Secret scan; все зеленые. Красный запуск: прислать лог упавшего шага.
2. В запуске CI зеленые задачи «No internet permission» и «Unit tests».
3. В запуске Android зеленые «APK» и «Sign the APK»; в сводке раздел «Подпись APK» со словами о временной подписи и строкой `certificate SHA-256 digest`; в Artifacts есть `UstnoKeyboard-Android-<полный SHA коммита>`.

Проверка на телефоне:
1. Скачать артефакт, распаковать, установить APK. Ожидается: на ветке T10 (без T2) в списке приложение «HeliBoard debug», клавиатура включается и печатает. Если стоит сборка с тем же идентификатором и другой подписью, установка откажет: сначала удалить ее.
2. После слияния T10 в `main` (ветка по умолчанию на GitHub): добавить секреты по `docs/github-build.md`, в Actions запустить Android кнопкой Run workflow. Ожидается: в сводке «Постоянный ключ», отпечаток совпадает с отпечатком своего ключа.
3. Удалить прежнюю клавиатуру, поставить этот APK. Запустить Android еще раз и поставить новый APK поверх. Ожидается: обновление ставится без удаления, настройки сохраняются.

## 7. Критерии приемки
1. В `.github/workflows/` только `ci.yml`, `android.yml`, `secret-scan.yml` (проверка 4), и они совпадают с файлами из `files/` (проверка 2).
2. У всех трех: комментарий после `name`, `permissions: contents: read`, запуск по push в `main`, `task/**`, `check/**` и `workflow_dispatch`, нет `pull_request` и `pull_request_target` (чтение файлов, проверка 8). У `checkout` стоит `persist-credentials: false`.
3. Все действия закреплены по SHA с комментарием версии (проверка 7), и эти SHA совпадают с SHA в `/workspace/uwumail/.github/workflows/` (`android.yml`, `ci.yml`, `secret-scan.yml`).
4. `ci.yml` выполняет `./gradlew testRunTestsUnitTest` на Java 21 и роняет запуск при `android.permission.INTERNET` в манифесте под `app/src`; при падении тестов выкладывает отчеты.
5. `android.yml` выполняет `./gradlew assembleDebugNoMinify` на Java 17 после установки NDK из `app/build.gradle.kts` и не выкладывает APK, если в нем есть разрешение на интернет.
6. Подписывает отдельная задача `sign` без `checkout`; секреты есть только в шаге `Sign` (проверка 9); без секретов подпись временная и это записано в `GITHUB_STEP_SUMMARY`; при одном секрете шаг завершается ошибкой.
7. У артефактов заданы `retention-days` и `if-no-files-found` (`error` у APK, `warn` у отчетов тестов); у `ci.yml` и `android.yml` есть `concurrency` с `cancel-in-progress: true`, у `secret-scan.yml` нет; в нем gitleaks 8.30.1 с проверкой SHA-256.
8. В `gradle.properties` и `XLinkTest.kt` добавлены только строки из шагов 6 и 7 (проверка 6).
9. `docs/github-build.md` совпадает с файлом из `files/` (проверка 3) и описывает создание ключа, оба секрета и скачивание APK.
10. `check.sh` проходит (проверка 1), лишних изменений нет (проверка 5), релизов, тегов и публикации в пайплайнах нет, ключей и паролей в репозитории нет.

## 8. Не делать
- Не менять содержимое файлов из `files/` и не набирать их вручную.
- Не менять `app/build.gradle.kts`, манифесты, `README.md`, `layouts.md`, остальные файлы `.github/`, `tasks/` (кроме своего отчета), PROCESS.md.
- Не запускать `./gradlew`, не скачивать программы и пакеты, не выполнять git-команды, меняющие состояние (в том числе `git rm`).
- Не создавать ключи и секреты, не добавлять релизы, теги и публикацию.

## 9. Остановиться и вернуть БЛОКЕР, если
- фрагмент «найти» отсутствует или встречается больше одного раза;
- проверка не проходит после точного выполнения шагов;
- нужно изменить файл, которого нет в разделе 3;
- файла из `files/` нет на месте.

## 10. Ответы на замечания
Круг 1, замечаний нет.
