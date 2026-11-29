# T3. Перенос распознавания из «Устно» в клавиатуру (GigaAM v4)

## 1. Цель
В клавиатуре появляется код распознавания речи моделью GigaAM v4 (русский и английский, с пунктуацией): захват звука, проверка и размещение файлов модели, распознавание, подготовка текста к вставке. Он собирается вместе с клавиатурой с библиотекой sherpa-onnx 1.13.8. APK содержит только `arm64-v8a`. Экранов, кнопок и новых разрешений эта задача не добавляет: для пользователя клавиатура работает как раньше.

## 2. Контекст

Рабочая копия: `/workspace/ustno-keyboard/.work/slot1` (ветка `task/T3-asr-port`, спека составлена на коммите `c40a9291`). Все пути к коду ниже от ее корня. Готовые новые файлы лежат в `/workspace/ustno-keyboard/tasks/work/T3-asr-port/files/`: их **копируют командой `cp`**, содержимое не набирают и не меняют. Руками правятся только `app/build.gradle.kts` и `app/proguard-rules.pro`.

### Что есть сейчас
- `app/build.gradle.kts`: строка 20 перечисляет четыре архитектуры; библиотеки распознавания нет; `minSdk = 21`; `ndkVersion = "28.0.13004108"`.
- `gradle.properties`: `org.gradle.configuration-cache=true`. Gradle 9.7.1, AGP 9.1.1, Kotlin 2.4.0.
- Сжатие R8 включено в сборках `release`, `nouserlib`, `debug`. Все они берут `app/proguard-rules.pro` (для `debug` это задано в блоке `androidComponents.onVariants`).
- Пакета `dev.ustno.keyboard.asr`, каталога `app/src/main/assets/models/` и файла `silero_vad.onnx` нет.
- `.github/workflows/ci.yml` запускает `testRunTestsUnitTest` (Java 21), `android.yml` собирает `assembleDebugNoMinify` (Java 17).

### Решения (приняты, не пересматривать)
- Решено владельцем: модель GigaAM v4, движок sherpa-onnx 1.13.8 остается, новая зависимость и `tokens.txt` v4 в репозитории разрешены (журнал `tasks/waves/W2026-11-29b.md`, `check-v4.md`).
- Решено: AAR скачивает задача Gradle `downloadSherpaOnnx` в `app/build/sherpa-onnx/` и принимает только при совпадении SHA-256. Каталог `app/build` git уже не отслеживает. Задача описана классом с входами и выходом, а не блоком `doLast` с переменными скрипта, как в «Устно», потому что в проекте включен кеш конфигурации. Зависимость задана через выход задачи, поэтому скачивание идет само перед компиляцией.
- Решено: файлы модели лежат в `noBackupFilesDir`, а не в `filesDir`, как в «Устно»: у клавиатуры `allowBackup="true"` (модель намного больше лимита копии), а восстановление настроек (`settings/preferences/BackupRestorePreference.kt`) переименовывает и удаляет `filesDir`.
- Решено: `ModelStore` не скачивает. Метод `install(spec, поток)` пишет во временный файл и дает ему настоящее имя только при совпадении размера и SHA-256. Прежний файл при неудаче остается. Замок общий для всех экземпляров.
- Решено: `ModelCatalog.files` это три файла, которые дает пользователь (encoder, decoder, joiner). `tokens.txt` входит в приложение, `Transcriber` кладет его рядом с моделью тем же проверяемым `install`. В «Устно» обрыв копирования оставлял неполный файл навсегда, а с неверным `tokens.txt` библиотека завершает процесс.
- Решено: `AudioCapture`, `Checksum`, `TextInsert` перенесены без изменения кода (новый пакет, заголовок лицензии, комментарий по-английски). Настройки распознавателя в `Transcriber` те же, что в «Устно».
- Решено: новые файлы получают заголовок `SPDX-License-Identifier: GPL-3.0-only`.
- Решено: тест каталога из `TextInsertTest` переехал в `ModelCatalogTest` и переписан без адресов; добавлены тесты `ModelStore`.
- Решено: задачу не делить: 13 файлов, из них 11 копируются готовыми, ручные правки это четыре фрагмента.
- Решено: пайплайны не меняются. Обе задачи сборки компилируют `app`, значит сами вызовут `downloadSherpaOnnx`; архитектуры в пайплайнах и тестах не упоминаются.

### Что проверено заранее здесь
- SHA-256 AAR `633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96` и размер 50129134 совпадают с полем `digest` официального выпуска `v1.13.8` (GitHub API) и с файлом из «Устно». Адрес выпуска отвечает 200.
- Внутри AAR (распакован во временной папке): `minSdkVersion 21`, разрешений в манифесте нет, `proguard.txt` пуст (поэтому нужно свое правило R8), классы ссылаются только на Java, Android и Kotlin (`jdeps`), метаданные Kotlin 1.7.1, сегменты всех `arm64-v8a` библиотек выровнены на 16 КБ, onnxruntime 1.28.2.
- Классы, конструкторы и свойства библиотеки, которые вызывает `Transcriber`, найдены в AAR через `javap`. Конструктор `OfflineRecognizer` бросает `IllegalArgumentException`, если библиотека не создала распознаватель.
- sherpa-onnx 1.13.8 запускает v4: прогон оркестратора на Linux aarch64, один образец (`check-v4.md`). Исходники это подтверждают: модель и декодер NeMo transducer в `v1.13.8` и `v2.0.3` совпадают, обязательные ключи метаданных, которые читает код, есть в [скрипте экспорта v4](https://huggingface.co/csukuangfj/sherpa-onnx-nemo-transducer-punct-giga-am-v4-ru-en-2026-11-28/blob/main/export-onnx-rnnt-v4-punct.py).
- Имена, размеры и SHA-256 трех файлов модели совпадают со [страницей источника](https://huggingface.co/csukuangfj/sherpa-onnx-nemo-transducer-punct-giga-am-v4-ru-en-2026-11-28/tree/main) (ревизия `963201ca`) и с `check-v4.md`. Файлы модели автор спеки не скачивал.
- `files/tokens.txt`: 9982 байта, SHA-256 совпадает с `check-v4.md`, идентификатор объекта git (начинается с `70ed28ed`) совпадает с названным на странице источника; 1025 строк с номерами 0..1024, последняя `<blk>`, как требует библиотека.
- `files/silero_vad.onnx`: копия из «Устно», размер и SHA-256 совпадают с файлом официального выпуска `asr-models` sherpa-onnx.
- Алгоритмы `DownloadVerifiedFile` и `ModelStore.install` переписаны на Java и прогнаны во временной папке на локальном AAR: скачивание, повторный запуск, замена испорченного файла, отказ при чужой сумме, отказ на неверном, коротком, длинном и бесконечном источнике. Это проверка логики, а не самого кода Kotlin.
- Четыре фрагмента «найти» встречаются ровно по одному разу; на копиях файлов после замен пробельных ошибок нет. Новые файлы проверены на пробелы и длину строк; выражения gitleaks 8.30.1, прогнанные по ним средствами Python, совпадений не дали.
- `AudioCapture.kt`, `Checksum.kt` и вызовы библиотеки в `Transcriber.kt` из «Устно» не менялись после его сборки 2026-10-22 (классы лежат в `/workspace/ustno/app/build`), то есть компилировались там с Kotlin 2.0.21.
- `check.sh` на копии до изменений: `CHECK OK`.

### Не проверено (покажет только сборка на GitHub)
- Компиляция Kotlin и скрипта `app/build.gradle.kts`: компилятора Kotlin, Gradle и Android SDK здесь нет.
- Вызов Android SDK `noBackupFilesDir`, Gradle API в `DownloadVerifiedFile` и вызовы JUnit 4.13.2 в новых тестах (`TemporaryFolder`, `assertThrows`): этих библиотек здесь нет, в репозитории такие вызовы не встречаются.
- Что AGP 9.1.1 с Gradle 9.7.1 и кешем конфигурации принимает локальный AAR, который появляется из задачи скачивания.
- Что раннер GitHub скачивает AAR; слияние манифестов и отсутствие разрешения на интернет в APK (шаг в `android.yml`).
- Тесты, в том числе соседние тесты HeliBoard.
- R8: сборки с `isMinifyEnabled` пайплайны не собирают, правило проверится только такой сборкой.

### Не проверено (покажет только телефон, не в этой задаче)
Загрузка библиотеки и модели v4 на Android, микрофон, качество и скорость распознавания. Код этой задачи из приложения еще не вызывается.

### Для оркестратора и следующих задач (имплементатор этого не делает)
- `docs/PLAN.md` всё еще называет GigaAM v3.
- T4: пользователь дает `encoder.int8.onnx` (240077125), `decoder.onnx` (4600143), `joiner.onnx` (2712927); принимает их `ModelStore.install`, не из главного потока; поток закрывает вызывающий; отменить копирование можно исключением из `onProgress`.
- T6: `AudioCapture` при постоянной ошибке `read` крутит цикл до `stop()`; `Transcriber` не освобождает распознаватель; `ensureLoaded` и `transcribe` бросают исключения; `isReady` сверяет только размер, а на испорченном содержимом библиотека может завершить процесс; модель VAD лежит в `assets/silero_vad.onnx`.
- До раздачи APK другим нужны уведомления о лицензиях GigaAM и Silero (MIT), sherpa-onnx (Apache-2.0), onnxruntime (MIT). Это отдельная задача.

## 3. Файлы
| Файл | Действие (изменить / создать / удалить) |
|---|---|
| `app/build.gradle.kts` | изменить |
| `app/proguard-rules.pro` | изменить |
| `app/src/main/java/dev/ustno/keyboard/asr/AudioCapture.kt` | создать |
| `app/src/main/java/dev/ustno/keyboard/asr/Checksum.kt` | создать |
| `app/src/main/java/dev/ustno/keyboard/asr/ModelCatalog.kt` | создать |
| `app/src/main/java/dev/ustno/keyboard/asr/ModelStore.kt` | создать |
| `app/src/main/java/dev/ustno/keyboard/asr/TextInsert.kt` | создать |
| `app/src/main/java/dev/ustno/keyboard/asr/Transcriber.kt` | создать |
| `app/src/main/assets/silero_vad.onnx` | создать |
| `app/src/main/assets/models/tokens.txt` | создать |
| `app/src/test/java/dev/ustno/keyboard/asr/ModelCatalogTest.kt` | создать |
| `app/src/test/java/dev/ustno/keyboard/asr/ModelStoreTest.kt` | создать |
| `app/src/test/java/dev/ustno/keyboard/asr/TextInsertTest.kt` | создать |

## 4. Шаги

### Шаг 1. Добавить задачу скачивания библиотеки
Файл: `app/build.gradle.kts`

Найти (ровно одно вхождение):
```
import com.android.build.api.variant.ApplicationVariant

plugins {
    id("com.android.application")
    kotlin("plugin.serialization") version "2.4.0"
    kotlin("plugin.compose") version "2.4.0"
}
```
Заменить на:
```
import com.android.build.api.variant.ApplicationVariant
import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application")
    kotlin("plugin.serialization") version "2.4.0"
    kotlin("plugin.compose") version "2.4.0"
}

/** Puts the file at [url] into [outputFile] and accepts it only if its SHA-256 is [sha256]. */
abstract class DownloadVerifiedFile : DefaultTask() {
    @get:Input
    abstract val url: Property<String>

    @get:Input
    abstract val sha256: Property<String>

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @TaskAction
    fun download() {
        val target = outputFile.get().asFile
        if (target.isFile && hash(target) == sha256.get()) return
        target.delete()
        target.parentFile.mkdirs()
        val part = File(target.parentFile, target.name + ".part")
        val connection = URI(url.get()).toURL().openConnection()
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000
        connection.getInputStream().use { input ->
            part.outputStream().use { output -> input.copyTo(output) }
        }
        val actual = hash(part)
        if (actual != sha256.get()) {
            part.delete()
            throw GradleException("SHA-256 mismatch for ${url.get()}: expected ${sha256.get()}, got $actual")
        }
        if (!part.renameTo(target)) throw GradleException("Cannot save ${target.path}")
    }

    private fun hash(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

// sherpa-onnx (speech recognition) is neither on Maven nor kept in git: the AAR comes from the official release.
val downloadSherpaOnnx = tasks.register<DownloadVerifiedFile>("downloadSherpaOnnx") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-1.13.8.aar")
    sha256.set("633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96")
    outputFile.set(layout.buildDirectory.file("sherpa-onnx/sherpa-onnx-1.13.8.aar"))
}
```

### Шаг 2. Оставить только `arm64-v8a`
Файл: `app/build.gradle.kts`

Найти (ровно одно вхождение):
```
            abiFilters.addAll(listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64"))
```
Заменить на:
```
            abiFilters.addAll(listOf("arm64-v8a"))
```

### Шаг 3. Подключить библиотеку
Файл: `app/build.gradle.kts`

Найти (ровно одно вхождение):
```
    // test
    testImplementation(kotlin("test"))
```
Заменить на:
```
    // speech recognition: the AAR is downloaded and verified by downloadSherpaOnnx
    implementation(files(downloadSherpaOnnx.flatMap { it.outputFile }))

    // test
    testImplementation(kotlin("test"))
```

### Шаг 4. Сохранить классы библиотеки при сжатии
Файл: `app/proguard-rules.pro`

Найти (ровно одно вхождение):
```
-dontobfuscate
```
Заменить на (после последней строки остается перевод строки):
```
-dontobfuscate

# sherpa-onnx (speech recognition): its native code reads fields of these classes by name
-keep class com.k2fsa.sherpa.onnx.** { *; }
```

### Шаг 5. Создать каталоги
```
mkdir -p /workspace/ustno-keyboard/.work/slot1/app/src/main/java/dev/ustno/keyboard/asr /workspace/ustno-keyboard/.work/slot1/app/src/main/assets/models /workspace/ustno-keyboard/.work/slot1/app/src/test/java/dev/ustno/keyboard/asr
```

### Шаг 6. Создать `AudioCapture.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/asr/AudioCapture.kt /workspace/ustno-keyboard/.work/slot1/app/src/main/java/dev/ustno/keyboard/asr/AudioCapture.kt
```

### Шаг 7. Создать `Checksum.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/asr/Checksum.kt /workspace/ustno-keyboard/.work/slot1/app/src/main/java/dev/ustno/keyboard/asr/Checksum.kt
```

### Шаг 8. Создать `ModelCatalog.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/asr/ModelCatalog.kt /workspace/ustno-keyboard/.work/slot1/app/src/main/java/dev/ustno/keyboard/asr/ModelCatalog.kt
```

### Шаг 9. Создать `ModelStore.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/asr/ModelStore.kt /workspace/ustno-keyboard/.work/slot1/app/src/main/java/dev/ustno/keyboard/asr/ModelStore.kt
```

### Шаг 10. Создать `TextInsert.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/asr/TextInsert.kt /workspace/ustno-keyboard/.work/slot1/app/src/main/java/dev/ustno/keyboard/asr/TextInsert.kt
```

### Шаг 11. Создать `Transcriber.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/asr/Transcriber.kt /workspace/ustno-keyboard/.work/slot1/app/src/main/java/dev/ustno/keyboard/asr/Transcriber.kt
```

### Шаг 12. Добавить модель VAD
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/silero_vad.onnx /workspace/ustno-keyboard/.work/slot1/app/src/main/assets/silero_vad.onnx
```

### Шаг 13. Добавить `tokens.txt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/tokens.txt /workspace/ustno-keyboard/.work/slot1/app/src/main/assets/models/tokens.txt
```

## 5. Тесты

### Шаг 14. Создать `ModelCatalogTest.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/test/ModelCatalogTest.kt /workspace/ustno-keyboard/.work/slot1/app/src/test/java/dev/ustno/keyboard/asr/ModelCatalogTest.kt
```

### Шаг 15. Создать `ModelStoreTest.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/test/ModelStoreTest.kt /workspace/ustno-keyboard/.work/slot1/app/src/test/java/dev/ustno/keyboard/asr/ModelStoreTest.kt
```

### Шаг 16. Создать `TextInsertTest.kt`
```
cp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/test/TextInsertTest.kt /workspace/ustno-keyboard/.work/slot1/app/src/test/java/dev/ustno/keyboard/asr/TextInsertTest.kt
```

## 6. Проверка
Все команды выполняются из `/workspace/ustno-keyboard/.work/slot1`. Gradle здесь не вызывается: `./gradlew` не выполнять, ничего не скачивать.

| № | Команда | Ожидаемый результат |
|---|---|---|
| 1 | `/workspace/ustno-keyboard/tasks/tools/check.sh /workspace/ustno-keyboard/.work/slot1` | последняя строка начинается с `CHECK OK` |
| 2 | `git status --short --untracked-files=all` | ровно 13 строк: ` M` у `app/build.gradle.kts` и `app/proguard-rules.pro`; `??` у остальных 11 файлов из раздела 3 |
| 3 | `git diff --numstat` | две строки: `59 1 app/build.gradle.kts` и `3 0 app/proguard-rules.pro` (разделитель в выводе: табуляция) |
| 4 | `sha256sum app/build.gradle.kts app/proguard-rules.pro` | `aa072609f9f6524a7b612e3d718132f5e11e140be5af4d5d7c8f3b2b4956ac89` и `dc2f9f322ed4271d30253615cc391750e0a0c1770e5e7fb2dba05af7c9dd6f33` в этом порядке |
| 5 | `for f in AudioCapture Checksum ModelCatalog ModelStore TextInsert Transcriber; do cmp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/asr/$f.kt app/src/main/java/dev/ustno/keyboard/asr/$f.kt && echo "same $f"; done` | шесть строк, каждая начинается с `same` |
| 6 | `for f in ModelCatalogTest ModelStoreTest TextInsertTest; do cmp /workspace/ustno-keyboard/tasks/work/T3-asr-port/files/test/$f.kt app/src/test/java/dev/ustno/keyboard/asr/$f.kt && echo "same $f"; done` | три строки, каждая начинается с `same` |
| 7 | `sha256sum app/src/main/assets/silero_vad.onnx app/src/main/assets/models/tokens.txt` | `9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6` и `4af4f59269ff664ea6a55838b12fa0cb5e07bd5e019202b4d38b3fbc9275e923` в этом порядке |
| 8 | команда 8 из блока под таблицей | `0` |
| 9 | команда 9 из блока под таблицей | пусто, код выхода 1 |
| 10 | команда 10 из блока под таблицей | пусто, код выхода 1 |
| 11 | `find . -name "*.aar"` | пусто |

```
# 8
grep -c -E "armeabi-v7a|x86" app/build.gradle.kts
# 9
grep -rnE "android\.permission\.(INTERNET|RECORD_AUDIO)" app/src --include=AndroidManifest.xml
# 10
grep -rnE "https?://|java\.net" app/src/main/java/dev app/src/test/java/dev
```

Проверка на GitHub (после отправки ветки, ее делает оркестратор с разрешения владельца):
1. Пайплайн CI зеленый. В журнале шага Unit tests есть задача `:app:downloadSherpaOnnx`; тесты `ModelCatalogTest`, `ModelStoreTest`, `TextInsertTest` не падают.
2. Пайплайн Android зеленый: APK собран, шаг проверки разрешений пройден.
3. Пайплайн Secret scan зеленый.
4. В APK из пайплайна Android (это zip) каталог `lib/` содержит только `arm64-v8a`, в нем есть `libsherpa-onnx-jni.so`, `libonnxruntime.so` и `libjni_latinime.so`.

Проверка на телефоне:
1. Установить APK из пайплайна Android (о подписи и установке поверх прежней сборки: `docs/github-build.md`). Ожидается: клавиатура устанавливается и появляется в списке клавиатур.
2. Набрать фразу на русской и английской раскладках. Ожидается: буквы вводятся, подсказки слов работают, клавиатура не закрывается.
3. Новых кнопок, экранов и запросов разрешений нет.

## 7. Критерии приемки
1. Изменены и созданы ровно 13 файлов из раздела 3 (проверка 2).
2. `app/build.gradle.kts` и `app/proguard-rules.pro` отличаются от прежних только четырьмя заменами из раздела 4 (проверки 3 и 4).
3. Шесть файлов пакета `dev.ustno.keyboard.asr` и три теста побайтно равны файлам из `files/` (проверки 5 и 6).
4. `silero_vad.onnx` и `tokens.txt` лежат в assets и имеют указанные SHA-256 (проверка 7).
5. AAR скачивается задачей `downloadSherpaOnnx` с официального выпуска `v1.13.8` и принимается только по SHA-256 `633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96` (чтение шага 1 в `app/build.gradle.kts`); самого AAR в рабочей копии нет (проверка 11).
6. В сборке одна архитектура `arm64-v8a` (проверка 8 и чтение блока `ndk`).
7. В `app/proguard-rules.pro` есть `-keep class com.k2fsa.sherpa.onnx.** { *; }`.
8. Разрешения на интернет и микрофон не добавлены, в новом коде нет адресов и сетевых классов (проверки 9 и 10).
9. `ModelCatalog.kt` называет файлы v4: `encoder.int8.onnx` 240077125, `decoder.onnx` 4600143, `joiner.onnx` 2712927 и `tokens.txt` 9982 с SHA-256 из `check-v4.md`.
10. `check.sh` проходит (проверка 1).

## 8. Не делать
- Не менять другие файлы: код HeliBoard, манифесты, `gradle.properties`, `.github/`, `docs/`, `.gitignore`.
- Не набирать и не править содержимое файлов из `files/`: только `cp`.
- Не копировать AAR, `tokens.txt` или модели из `/workspace/ustno`.
- Не запускать `./gradlew`, ничего не скачивать.
- Не добавлять разрешения, экраны, кнопки и зависимости, кроме указанной.
- Не выполнять git-команды, меняющие состояние.

## 9. Остановиться и вернуть БЛОКЕР, если
- фрагмент «найти» отсутствует или встречается больше одного раза;
- файл из `files/`, нужный шагу, отсутствует;
- файл, который шаг должен создать, уже есть в рабочей копии с другим содержимым;
- проверка не проходит после точного выполнения шагов;
- нужно изменить файл, которого нет в разделе 3.

## 10. Ответы на замечания
Первый круг: замечаний критика еще нет. Дополнение владельца о GigaAM v4 и `check-v4.md` учтены: модель, имена, размеры и суммы v4, движок 1.13.8 без изменений, `tokens.txt` берется из `files/`.
