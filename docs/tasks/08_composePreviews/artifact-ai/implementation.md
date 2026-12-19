# Реализация задачи 08

В ветке `feature/08-composePreviews` добавлены три приватных превью в `RatexTheme`. В `ListCurrencyRateScreen.kt` показаны экран с базовой валютой USD и тремя курсами и отдельная строка JPY. В `SelectCurrencySheet.kt` показана панель с поиском, выбранным USD и двумя другими валютами. Фабрика `CurrencyDomain.getInstance(code)` получает локализованные названия без URL изображений. Код действующих компонентов не менялся.

## Проверки

- `./gradlew assembleDevDebug ktlintCheck :app:lintDevRelease :app:lintProdRelease test` завершился успешно. Пройдено по 136 тестов в devDebug и prodDebug. Lint выдал по 35 предупреждений вне изменённых файлов, ошибок нет.
- Через `android preview render '?app@devDebug'` с Gradle в режиме `--offline` получены и визуально проверены три отдельных PNG. Все требуемые элементы видны, размеры мест под изображения сохранены. В самой Android Studio рендер не проверялся.
- Независимое ревью кода завершено без замечаний.
