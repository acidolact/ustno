# Модели распознавания текста (T26)

Пакет `dev.ustno.keyboard.scan.ocr`. Всё работает на устройстве, только `arm64-v8a`, сеть не нужна.

## Модели

Источник: Hugging Face `monkt/paddleocr-onnx`, ревизия `7b02d0a30a07ba2b92ad1ff5a8941ae2c633de65` (закреплена в `app/build.gradle.kts`). Лицензия Apache-2.0 (в карточке репозитория; исходные модели PaddleOCR, PaddlePaddle Authors, тоже Apache-2.0). Это конвертация официальных моделей PaddleOCR в ONNX (opset 11).

| Файл в APK (`assets/ocr/`) | Что это | Путь в репозитории | Размер, байт | SHA-256 |
|---|---|---|---|---|
| `ppocrv3_mobile_det.onnx` | детектор строк PP-OCRv3 mobile | `detection/v3/det.onnx` | 2 429 873 | `ee40e80071ba3a320d4efda75f3e22047a7d049e9bf7bcaaf9daea23fc21b935` |
| `ppocrv5_eslav_mobile_rec.onnx` | распознаватель PP-OCRv5 mobile, восточнославянский (русский, украинский, белорусский, болгарский) плюс латиница | `languages/eslav/rec.onnx` | 7 870 092 | `dc6bf0e855247decce214ba6dae5bc135fa0ad725a5918a7fcfb59fad6c9cdee` |
| `ppocrv5_eslav_dict.txt` (лежит в git) | словарь распознавателя, 517 символов | `languages/eslav/dict.txt` | 1 663 | `3e95f1581557162870cacdba5af91a4c6be2890710d395b0c3c7578e7ee5e6eb` |

Модели в git не лежат: сборка скачивает их с проверкой SHA-256 (как модель речи), имена и хеши повторены в `OcrModelCatalog` и проверяются `OcrModelCatalogTest`. Сборка `runTests` их не скачивает.

Почему детектор v3, а не v5: в том же репозитории детектор v5 весит 84 МБ (серверный), v3 mobile 2,3 МБ. Классификатор угла строки (`PP-LCNet_x1_0_textline_ori`, 6,7 МБ) не включен: он нужен для перевернутого текста, а при съемке камерой кадр обычно стоит правильно. Вертикальный и перевернутый текст не поддерживаются.

Формат моделей (проверен по файлам): детектор принимает `x` `[N,3,H,W]` (RGB, `x/255`, минус среднее `0.485,0.456,0.406`, деленное на `0.229,0.224,0.225`), отдает карту вероятностей `[N,1,H,W]`. Распознаватель принимает `x` `[N,3,48,W]` (`x/127.5-1`), отдает `[N,T,519]`: пустой символ, 517 символов словаря, пробел.

## Библиотека onnxruntime и sherpa-onnx

В APK уже есть `libonnxruntime.so` внутри sherpa-onnx 1.13.8 (внутри строка версии 1.28.2, 22,2 МБ). Для Java-интерфейса добавлен `com.microsoft.onnxruntime:onnxruntime-android:1.28.0` (Maven Central, MIT; AAR SHA-256 `f351a0638696f54b35184290dbc001d66daae17281ad0b548d2c70347d53b8a9`), в нем свой `libonnxruntime.so` (28,6 МБ) и `libonnxruntime4j_jni.so` (112 КБ). Два одноименных файла дали бы ошибку упаковки, поэтому в `packaging.jniLibs` стоит `pickFirsts += "lib/arm64-v8a/libonnxruntime.so"`. Какой из двух файлов попадет в APK, заранее не известно. Версия 1.28.0 выбрана так, чтобы подошел любой: Java-часть запрашивает C API версии 28, обе библиотеки его дают, а sherpa-onnx просит версию 28 и от обеих получает ее. Нужно проверить на телефоне, что и речь, и сканирование работают (см. отчет T26).

`onnxruntime-android` объявляет minSdk 24, приложение 21: в манифест добавлено `<uses-sdk tools:overrideLibrary="ai.onnxruntime"/>`, а `OcrSupport.isSupported()` выключает сканирование ниже API 24.

## Скорость и размер

Детектор получает кадр с длинной стороной не более 960 px (кратно 32), строки читаются из полного кадра. Один поток работы, не более 60 строк. Для живого режима `FrameGate` пропускает кадры, пока предыдущий не обработан.

Вклад в APK: модели 10,3 МБ (хранятся без сжатия), `libonnxruntime4j_jni.so` и Java-классы около 0,2 МБ, `libonnxruntime.so`: 0 МБ, если выбран файл из sherpa-onnx, и +6,4 МБ (около +2,6 МБ сжатыми), если из onnxruntime-android.

## libonnxruntime4j_jni.so (patched copy)
`app/src/main/jniLibs/arm64-v8a/libonnxruntime4j_jni.so` is the library from `onnxruntime-android` 1.28.0 (MIT) with one change: the required symbol version `VERS_1.28.0` of `OrtGetApiBase` is renamed to `VERS_1.28.2` (string in `.dynstr` and its ELF hash in `.gnu.version_r`, same length).
Reason: the APK contains the `libonnxruntime.so` of sherpa-onnx (speech), which exports `OrtGetApiBase@VERS_1.28.2`; the stock JNI asks for `VERS_1.28.0` and the keyboard crashed with `UnsatisfiedLinkError: cannot locate symbol "OrtGetApiBase"` (2026-12-04). Maven has no onnxruntime-android 1.28.2. Both libraries speak C API version 28.
When sherpa-onnx or onnxruntime-android is updated, check `readelf --dyn-syms` of both files: the version tags must match; then this copy can be dropped.
