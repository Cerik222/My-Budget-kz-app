# My Budget kz

Мультивалютты жеке қаржы есебіне арналған Android қолданбасы (Kotlin, Jetpack Compose, Material 3).
Курс дәрістерінің (2–15 дәрістер) негізінде жасалған:

- **Room (`MyBudgetDatabase`, v2 + `Migration(1, 2)`)** — кірістер/шығыстар мен валюта бағамдарын жергілікті сақтау (**offline-first**).
- **Retrofit + OkHttp + Gson (`open.er-api.com`)** — 10 с таймаут, `retryWithBackoff`, `HttpException`/`IOException` бөлек өңдеу, релизде лог өшірулі.
- **WorkManager (`RatesSyncWorker`)** — интернет қосылғанда бағамдарды 12 сағат сайын фонда жаңарту (`ExistingPeriodicWorkPolicy.KEEP`).
- **Jetpack Compose + Flow (`StateFlow`, `SharedFlow`, `combine`, `debounce(300)`)** — 4 экран: Басты, Аналитика (`groupingBy`), Бағам + Конвертер, Профиль.
- **Сапа және релиз:** `StrictMode` (debug), `LeakCanary 2.14` (debug), R8 (`isMinifyEnabled = true`), JUnit + `kotlinx-coroutines-test`.

## Іске қосу және тест

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
```
