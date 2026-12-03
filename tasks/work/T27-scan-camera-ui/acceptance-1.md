ВЕРДИКТ: ПРИНЯТО (с условиями слияния, см. ниже)

# Приемка T27, попытка 1 (слот `.work/slot3`)

Проверено чтением кода и ресурсов; компиляции, lint и тестов нет (нет SDK). `check.sh slot3`: `CHECK OK (пропущено: компиляция Kotlin, тесты, сборка APK)`.

## Критерии готовности
| Критерий | Итог | Чем подтверждено |
|---|---|---|
| Собирается | не проверено, по коду вероятно | все импорты, классы и методы сверены (ниже); сборка на GitHub |
| Тесты логически верны | выполнен (по расчету) | вручную пройдены ScanSelection, ScanLayout, ScanGeometry, FakeOcrEngine, XUstnoScanToolbarTest; Mockito 5.23 и Robolectric есть в build.gradle.kts |
| Режим открывается и закрывается | выполнен | `KeyCode.SCAN` (-10055, свободен) -> `KeyboardActionListenerImpl` -> `LatinIME.openScan()` -> `ScanController.open()`; закрытие: крестик, «клавиши», все точки ниже |
| Раскладка меняется по ширине | выполнен | `ScanView.applyWidth` (>= 520 dp: боковой список, иначе нижняя панель); альбом на телефоне `MATCH_PARENT` (окно IME и InputView и так MATCH_PARENT, `updateSoftInputWindowLayoutParameters`), портрет и Fold по высоте клавиатуры; касания на весь экран `visibleTopY = 0` |
| Разрешение запрашивается | выполнен | `CAMERA` + `uses-feature camera/autofocus required=false`; запрос только при открытии режима (`CameraPermissionActivity`, по образцу `MicPermissionActivity`, `shouldOpenAppSettings` существует); экран «Нужен доступ к камере»; отказ оставляет клавиатуру рабочей (кнопка «клавиши» скрыта, но крестик есть) |
| Камера не держится открытой | выполнен | `mScan.close()` в `setInputView`, `onStartInput`, `onFinishInputView`, `onFinishInput`, `onWindowHidden`, `onDestroy`; плюс `onDetachedFromWindow` и смена конфигурации; `CameraSession.stop()` делает `unbindAll`, гасит фонарь, уничтожает lifecycle, закрывает поток |

## Сверка с постановкой
- INTERNET не добавлен (`grep` по манифесту пусто). Логов (`Log.`, `println`) в `dev/ustno/keyboard/scan` нет; кадры и текст только в памяти, bitmap-ы освобождаются (recycle).
- Поле пароля: `TextInsert.isSensitiveField` блокирует открытие (сверх постановки, уместно).
- Вставка как у голоса: `finishInput`, `TextInsert.prepare`, `onTextInput`.
- Подсветка телефонов/почты не делалась: верно. Заглушка `FakeOcrEngine` через `ScanOcr.create`: верно.
- Кнопка скана: `ToolbarKey.SCAN`, значок `ic_scan_text`, включена по умолчанию; для старых установок `upgradeToolbarPref` добавляет ее включенной только в основной панели. Все exhaustive `when` по `ToolbarKey` (3 набора значков, `getCodeForToolbarKey`) дополнены; `getCodeForToolbarKeyLongClick` и `setToolbarButtonActivatedState` имеют `else`.
- Правки HeliBoard минимальны: `InputView` (пропуск перехвата, пока скан виден; `mActiveForwarder` существует), `LatinIME` (вызовы `mScan`), `KeyCode`, `ToolbarUtils`, `KeyboardIconsSet`, `input_view.xml`, `build.gradle.kts` (versionCode 4202 и 4 зависимости CameraX 1.4.2: последняя ветка с minSdk 21, владелец разрешил).

## Ресурсы (проверено скриптом)
Все `@drawable/@string/@style/@id` из `ustno_scan_view.xml` и Kotlin существуют; ни одного отсутствующего id/строки; дублей имен строк нет; каждая строка есть в `values-ru`; `scan` не конфликтует с существующими. `ScanView`/`ScanBoxesView` имеют конструктор `(Context, AttributeSet?)`. Манифест: активность `CameraPermissionActivity` (exported=false). XML лежит в формате, `check.sh` OK (xmllint в среде нет).

## CameraX 1.4.2 (по памяти API, SDK нет)
`ProcessCameraProvider.getInstance`, `bindToLifecycle(owner, selector, preview, still, analysis)`, `ResolutionSelector`/`AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY`/`ResolutionStrategy(Size, FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)`, `OUTPUT_IMAGE_FORMAT_RGBA_8888`, `ImageProxy.toBitmap()` (с 1.3), `OnImageCapturedCallback`, `PreviewView.implementationMode/surfaceProvider`, `enableTorch`, `hasFlashUnit` существуют. Свой `LifecycleOwner` для службы корректен; откат на привязку без анализа при `IllegalArgumentException` есть.

## Совпадение с T26 (slot1, ветка task/T26-ocr-engine)
Сигнатуры совпадают: `interface OcrEngine { suspend fun recognize(bitmap: Bitmap): List<OcrBlock>; fun close() }` и `data class OcrBlock(text, left, top, right, bottom)` (Int), пакет тот же.
**Расхождение по файлам, даст конфликт слияния:**
1. T26 хранит `OcrBlock` и `OcrEngine` в одном файле `ocr/OcrEngine.kt`; T27 делит на `OcrEngine.kt` и `OcrBlock.kt`. Файл `OcrEngine.kt` добавлен в обеих ветках с разным содержимым: конфликт add/add.
2. Если взять версию T26 для `OcrEngine.kt`, а `OcrBlock.kt` из T27 оставить, получится двойное объявление `OcrBlock` (ошибка компиляции). **Решение при слиянии: взять `OcrEngine.kt` из T26 целиком и удалить `ocr/OcrBlock.kt` из T27** (проще: слить T26 первой). `FakeOcrEngine.kt` у T26 нет, конфликта нет.
3. `app/build.gradle.kts`: обе ветки правят блок `dependencies` рядом (T27 после sherpa, T26 onnxruntime): ожидаем тривиальный конфликт; версию кода T26 не меняет, 4202 останется.

## Замечания (по важности)
- Средняя. `ScanController.kt:187-196, 252-299`: живое распознавание и распознавание снимка могут идти по одному `engine` одновременно (затвор при незавершенном живом кадре). Для заглушки безвредно; в T28 с реальным `OnnxOcrEngine` нужна проверка на потокобезопасность или ожидание `busy`.
- Низкая. `InputView.java:70`: `findViewById` на каждое касание (дешево, но можно кэшировать).
- Низкая. `ScanController.kt:85-88`: при смене конфигурации режим закрывается (осознанное упрощение, записано в комментарии).
- Низкая. Кнопка вспышки: вид включенного состояния зависит от `ustno_scan_round_bg`/`isActivated`, не проверял глазами.

## Не проверено
Компиляция, lint (`abortOnError=true`), запуск тестов, реальная работа камеры, поведение окна в альбоме и на Fold, графика экрана и совпадение с макетом глазами: только на сборке GitHub и на телефоне.
