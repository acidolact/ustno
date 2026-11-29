ВЕРДИКТ: СДЕЛАНО

# Отчет T10, реализация, круг 1 (report-1.md не записан: запись файлов мне не разрешена, отчет здесь)

Рабочая копия: /workspace/ustno-keyboard/.work/slot1 (ветка task/T10-github-ci). Git-команды, меняющие состояние, не выполнялись. Ничего не отправлено, не скачано, gradlew не запускался.

## Предпосылки
- .github/workflows содержал build-debug-apk.yml и build-test-auto.yml.
- Фрагмент шага 6 (`org.gradle.jvmargs=-Xmx1024m`) найден в gradle.properties один раз.
- Фрагмент шага 7 (`private fun checkLink(link: String) {` плюс строка `if (link.contains("wiki/"))`) найден в XLinkTest.kt, отступы совпали.

## Выполненные шаги
1. cp files/ci.yml в .github/workflows/ci.yml: сделано.
2. cp files/android.yml в .github/workflows/android.yml: сделано.
3. cp files/secret-scan.yml в .github/workflows/secret-scan.yml: сделано.
4. rm .github/workflows/build-debug-apk.yml: сделано.
5. rm .github/workflows/build-test-auto.yml: сделано.
6. gradle.properties: после `org.gradle.jvmargs=-Xmx1024m` добавлены две строки (комментарий и `android.onlyEnableUnitTestForTheTestedBuildType=false`). Правка через Edit.
7. XLinkTest.kt: после `private fun checkLink(link: String) {` добавлена строка `if (BuildConfig.BUILD_TYPE == "runTests") return // other sites must not fail the CI build`. Правка через Edit.
8. cp files/github-build.md в docs/github-build.md: сделано.

## Вывод проверок
- Проверка 1, `check.sh /workspace/ustno-keyboard/.work/slot1`, последняя строка: `CHECK OK (пропущено: компиляция Kotlin, тесты, сборка APK)`. Код возврата я не зафиксировал отдельно (команда шла через `tail`), но последняя строка `CHECK OK`.
- Проверка 2: `same ci.yml`, `same android.yml`, `same secret-scan.yml`.
- Проверка 3: `same`.
- Проверка 4: `ls .github/workflows` дал `android.yml`, `ci.yml`, `secret-scan.yml`.
- Проверка 5: `git status --short` дал 8 строк (см. ниже).
- Проверка 6: `1 0 app/src/test/java/helium314/keyboard/XLinkTest.kt`, `2 0 gradle.properties`.
- Проверка 7: `0`.
- Проверка 8: `pull_request` в workflows не найден (пустой вывод).
- Проверка 9: ровно две строки в android.yml: `KEYSTORE: ${{ secrets.USTNO_ANDROID_CI_KEYSTORE_BASE64 }}` (строка 100) и `KEYSTORE_PASSWORD: ${{ secrets.USTNO_ANDROID_CI_KEYSTORE_PASSWORD }}` (строка 101).
- Проверка 10: пустой вывод (пробелов в конце строк нет).

## git status --short
```
 D .github/workflows/build-debug-apk.yml
 D .github/workflows/build-test-auto.yml
 M app/src/test/java/helium314/keyboard/XLinkTest.kt
 M gradle.properties
?? .github/workflows/android.yml
?? .github/workflows/ci.yml
?? .github/workflows/secret-scan.yml
?? docs/github-build.md
```

## Не проверено
- Компиляция, тесты, сборка APK, Gradle (по постановке здесь не запускаются).
- Сам YAML не разбирался парсером, проверены только совпадение с files/, список `uses:` и отсутствие `pull_request`.
- Совпадение SHA с образцом UwUMail и SHA-256 gitleaks: в мои проверки раздела 6 это не входит, не сверялось.
- Поведение пайплайнов на GitHub: не запускалось.
