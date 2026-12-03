# T26 отчет исполнителя 1 (сокращенно оркестратором)
ВЕРДИКТ: СДЕЛАНО. Не компилировалось и не запускалось (нет SDK).
- Пакет `dev.ustno.keyboard.scan.ocr` в slot1: OcrEngine/OcrBlock, OnnxOcrEngine (onnxruntime-android 1.28.0), OcrSupport, FrameGate, CtcDecoder, TextDetection, Paragraphs, OcrImage, OcrModelCatalog. Тесты юнит и инструментальные (картинки рисуются Canvas).
- Модели: HF `monkt/paddleocr-onnx` рев. 7b02d0a3, Apache-2.0: det PP-OCRv3 mobile 2,43 МБ, rec PP-OCRv5 eslav mobile 7,87 МБ (рус+лат), словарь в git. Скачиваются при сборке с проверкой SHA-256 (в git не лежат). Хеши в `docs/ocr-models.md`.
- Конфликт `libonnxruntime.so` со sherpa-onnx: `pickFirsts`; какая библиотека попадет в APK, неизвестно: проверить речь и скан на телефоне. `tools:overrideLibrary` для minSdk 24, ниже API 24 скан выключен.
- Размер: +10,5...13 МБ расчетно. Скорость и точность не измерены. Порядок каналов RGB (возможно BGR).
- Правки HeliBoard: build.gradle.kts, proguard-rules.pro, AndroidManifest.xml (1 строка), docs/ocr-models.md.
