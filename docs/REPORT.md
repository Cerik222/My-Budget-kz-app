# Есеп (PDF негізі): My Budget kz

- **Пән:** Android мобильді қолданба жасау (Kotlin, Jetpack Compose)
- **Тақырып №1:** Мультивалютты жеке қаржы есебі (Room, API бағамдары, `groupingBy` аналитика)
- **GitHub сілтемесі:** https://github.com/Cerik222/My-Budget-kz-app
- **Пакет:** `kz.mybudget` (Gradle JDK 21)
- **Release APK (R8):** `app/build/outputs/apk/release/app-release.apk` (R8 қосулы: **1.54 МБ**; debug APK: **17.91 МБ**)

---

## 1. Команда және рөлдер

| Қатысушы | GitHub | Жауапкершілік аймағы | Негізгі файлдар және PR-лар |
|---|---|---|---|
| **Бақытбек** | `Cerik222` | Room (`transactions`, `Migration 1→2`), `OfflineTransactionRepository`, `Extensions`, Басты экран, Операция қосу | `MyBudgetDatabase.kt`, `Entities.kt`, `Mappers.kt`, `Repositories.kt`, `Extensions.kt`, `HomeScreen.kt`, `AddTransactionScreen.kt`, `MyBudgetKz_Report.pdf` |
| **Нұрасыл** | `tiderk2-source` | Retrofit/OkHttp (`open.er-api.com`), `RateEntity`/`RateDao`, `Retry`, `NetworkRatesRepository`, `RatesScreen`, `CurrencyPicker`, Профиль, `WorkManager` | `RatesApi.kt`, `RatesResponseDto.kt`, `Retry.kt`, `RatesScreen.kt`, `ProfileScreen.kt`, `RatesSyncWorker.kt`, `NetworkAndRetryTest.kt`, `ViewModelsTest.kt`, `docs/REPORT.md` (PR #1, PR #6, `nurasyl/workmanager-and-docs`) |
| **Нұрдаулет** | `Nurdau2499` | `CurrencyConverter`, `Analytics` (`groupingBy` + кеңестер), ортақ UI (`CommonUi`), тақырып (`Theme.kt`), навигация (`MyBudgetNavHost.kt`), Аналитика экраны, `StrictMode`, `LeakCanary`, R8, QA, презентация және есеп | `Analytics.kt`, `AnalyticsScreen.kt`, `CommonUi.kt`, `Theme.kt`, `MyBudgetNavHost.kt`, `DomainAndUtilsTest.kt`, `proguard-rules.pro`, `docs/REPORT.md`, `docs/TEST_CHECKLIST.md`, `docs/PRESENTATION.md` (PR #2, PR #3, PR #4, `nurdaulet/day3-qa-and-presentation`) |

---

## 2. Архитектура және 2–15 дәріс талаптарының орындалуы

- **MVVM + қолмен DI (`AppContainer` + `AppViewModelProvider`)** — 15-дәріс (Hilt/Koin қолданылмаған).
- **Offline-first / Single source of truth** — экрандар деректі тек Room-нан (`Flow`) оқиды; желі өшкенде қолданба құламайды, сақталған деректі және түсінікті қатені көрсетеді (13-дәріс).
- **Аналитика және реактивті ағындар:**
  - `domain/Analytics.kt`: `groupingBy { it.first }.fold(0.0)` (4-дәріс) арқылы санаттар бойынша шығыс сомасы мен пайызы, `sealed class AnalyticsInsight` (`TopExpenseCategory`, `SavingsRate`) кеңестері.
  - `ui/analytics/AnalyticsScreen.kt`: `combine(...)` + `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState.Loading)` + `sealed class AnalyticsUiState` (12 және 15-дәрістер); UI тек Material 3 компоненттерімен (`ElevatedCard`, `Card`, `LinearProgressIndicator`, `FilterChip`, `Canvas`-сыз, 11-дәріс).
- **Қате өңдеу:** `withTimeoutOrNull`, `retryWithBackoff` (тек `IOException`, `CancellationException` жұтылмайды), `HttpException` мен бос жауап бөлек өңделеді (10 және 13-дәріс).
- **Желі қабаты, офлайн-кэш және WorkManager (8, 10, 12, 13-дәрістер — Нұрасыл):**
  - **OkHttp + Retrofit (`RatesApi.kt`, `RatesResponseDto.kt`):** `open.er-api.com` (`GET v6/latest/USD`, `BuildConfig.RATES_BASE_URL`, API кілті қажет емес). `OkHttpClient`-те 10 секундтық `connectTimeout` және `readTimeout`, `HttpLoggingInterceptor` debug сборкада `Level.BODY`, ал release-те `Level.NONE`.
  - **Retry және offline-first (`Retry.kt`, `NetworkRatesRepository`):** `retryWithBackoff(times = 3, initialDelayMillis = 500L, factor = 2.0)` тек `IOException` кезінде экспоненциалды кідіріспен қайталайды, `CancellationException` міндетті түрде қайта лақтырылады (`throw e`). `RatesViewModel` бағамдарды тек Room-нан (`RateDao.observeAll()`) оқиды, іздеуде `debounce(300)` + `distinctUntilChanged()`, «Негізгі» / «Барлығы» `FilterChip` сүзгісі, бос іздеуге `EmptyView` және 24 сағаттан асқанда ескіру ескертуі бар. `ProfileScreen`-де баптау сақталғанда `SharedFlow` арқылы «Сақталды» `Snackbar` шығады.
  - **Фондық синхрондау (`RatesSyncWorker.kt`, `MyBudgetApp.kt`, 8-дәріс):** `CoroutineWorker` 12 сағат сайын (`PeriodicWorkRequestBuilder`) тек интернет қосылғанда (`Constraints(NetworkType.CONNECTED)`) бағамдарды жаңартады; қайталау саясаты — `BackoffPolicy.EXPONENTIAL` (30 с), қайталанудан қорғау — `enqueueUniquePeriodicWork("rates_periodic_sync", ExistingPeriodicWorkPolicy.KEEP, ...)`. Желі не таймаут қатесінде `Result.retry()`, басқа қателерде `Result.failure()` қайтарады.
- **Тестілеу:** JUnit + `kotlinx-coroutines-test` (`runTest`, `MainDispatcherRule`, Fake репозиторийлер) — `./gradlew testDebugUnitTest` **30/30 тест жасыл**.
- **Тақырып және бейімделгіштік:** Жарық/қараңғы тақырып (`Theme.kt`), `LocalMoneyColors`, `@Preview` (`Light`, `Dark`, `widthDp = 320`), тар экранда мәтін қабаттаспауы (`maxLines = 1`, `TextOverflow.Ellipsis`).

---

## 3. Сапа тексеруі және R8 релиз (14–15 дәрістер)

### 3.1. StrictMode және LeakCanary (тек Debug сборкада)

- `MyBudgetApp.kt` ішінде тек `if (BuildConfig.DEBUG)` шартымен `StrictMode.ThreadPolicy` (`detectDiskReads`, `detectDiskWrites`, `detectNetwork`, `penaltyLog`) қосылған.
- `app/build.gradle.kts` ішінде `debugImplementation("com.squareup.leakcanary:leakcanary-android:2.14")` қосылған (release APK-ға кірмейді).

### 3.2. Debug және Release (R8) APK өлшемдерін салыстыру

`app/build.gradle.kts` ішінде `isMinifyEnabled = true` және `isShrinkResources = true` қосылған. `app/proguard-rules.pro` файлында Gson DTO (`kz.mybudget.data.remote.dto.**`), Room Entity (`kz.mybudget.data.local.entity.**`) және `enum` модельдер (`kz.mybudget.domain.model.**`) `-keep` ережелерімен қорғалған.

| Сборка түрі | Файл | Көлемі (МБ) | Ескертпе |
|---|---|---:|---|
| **Debug** | `app-debug.apk` | **17.91 МБ** | R8 өшірулі, LeakCanary және debug ақпараты бар |
| **Release (R8)** | `app-release.apk` | **1.54 МБ** | **−91.4% (шамамен 11.6 есе кіші)**, `isMinifyEnabled = true` + `isShrinkResources = true` |

### 3.3. Скриншоттар (`docs/screenshots/`)

Эмулятордан түсірілген 5 экран скриншоты қосылды, ал сапа тексеруінің скриншоттары (LeakCanary, Memory Profiler) құрылғыда түсіріліп қосылады:

- [x] `docs/screenshots/screen_1_home.png` — Басты экран
- [x] `docs/screenshots/screen_2_add.png` — Операция қосу / өңдеу экраны
- [x] `docs/screenshots/screen_3_analytics.png` — Аналитика және кеңестер экраны
- [x] `docs/screenshots/screen_4_rates.png` — Валюта бағамы, `FilterChip` және конвертер экраны
- [x] `docs/screenshots/screen_5_profile.png` — Профиль және баптаулар экраны
- [ ] `docs/screenshots/leakcanary.png` — LeakCanary 2.14: **0 leaks** (жад ағуы жоқ)
- [ ] `docs/screenshots/memory_profiler.png` — Android Studio Memory Profiler (тұрақты жад қолданысы)
- [ ] `docs/screenshots/database_inspector.png` — Room Database Inspector (`transactions`, `rates` кестелері)

### 3.4. Cold Start уақыты (Logcat: `Displayed kz.mybudget/.MainActivity`, 5 рет)

Қолданбаны толық жауып 5 рет іске қосқандағы Logcat `Displayed` көрсеткіштері:

| Іске қосу № | Logcat `Displayed` уақыты (мс) | Ескертпе |
|---:|---|---|
| 1 | _[толтыру керек]_ | Cold start |
| 2 | _[толтыру керек]_ | Cold start |
| 3 | _[толтыру керек]_ | Cold start |
| 4 | _[толтыру керек]_ | Cold start |
| 5 | _[толтыру керек]_ | Cold start |
| **Орташа мән** | **_[толтыру керек]_ мс** | **Норма: < 1000 мс** |

---

## 4. ЖИ құралдарын қолдану (ПМУА 007-26 регламенті)

ПМУА 007-26 регламентіне сәйкес жоба барысында жасанды интеллект құралдарын пайдалану ашық түрде көрсетіледі:

- **Қолданылған құралдар:** AI код көмекшісі (Google Antigravity / Gemini).
- **Қандай тапсырмалар үшін қолданылды:**
  - MVVM қаңқасы мен Room / Retrofit / WorkManager шаблон кодын жылдам дайындау.
  - `domain/Analytics.kt` (`groupingBy` және қаржылық кеңестер `AnalyticsInsight`), `AnalyticsScreen.kt` (Material 3 `Card`), `@Preview` (жарық/қараңғы және кішкентай экран) және JUnit тесттерін (`DomainAndUtilsTest.kt`) жазу.
  - `proguard-rules.pro` ережелерін тексеру және есеп құрылымын (`docs/REPORT.md`) рәсімдеу.
- **Команданың (соның ішінде Нұрдаулеттің) өзі тексерген және қайта өңдеген бөлігі:**
  - Тек курстың 2–15 дәрістерінде өтілген тәсілдер ғана қалдырылды (Hilt, Koin, RxJava және дәрісте жоқ `Canvas` графикасы алынып, Material 3 `LinearProgressIndicator` пен `Card` қолданылды).
  - Барлық PR-лар жеке веткалармен (`nurdaulet/analytics-insights`, `nurdaulet/theme-previews`, `nurdaulet/quality-and-report`, `nurdaulet/day3-qa-and-presentation`) тексеріліп, `./gradlew testDebugUnitTest` (JDK 21) арқылы **30 / 30** unit-тесттің өтуі расталды.
  - Android Studio-да жарық/қараңғы режим, кішкентай экран (`320dp`), офлайн режим, LeakCanary және R8 release APK тексеріліп, қорғау сұрақтарына (`groupingBy`, `stateIn`, `LeakCanary`, `R8`) дайындық жасалды.
- **Нұрасылдың (`tiderk2-source`) жеке үлесі және тексерген бөлігі:**
  - 3 бөлек ветка/PR арқылы өз аймағын жетілдірді: `nurasyl/network-and-error-tests` (PR #1), `nurasyl/rates-and-profile-ux` (PR #6), `nurasyl/workmanager-and-docs`.
  - Желі және қате өңдеу бөлігінде `HttpException` (404/500 → `SERVER`, қайталанбайды), `SocketTimeoutException` пен `withTimeoutOrNull` (`TIMEOUT`), офлайн кезде Room кэшінің сақталуы, `NetworkModule` (10 с таймаут, `BODY`/`NONE`), `RatesResponseDto` JSON парсингі және `RatesSyncWorker` (`Result.retry()` / `Result.success()` / `Result.failure()`, 12 сағ + `CONNECTED` + `EXPONENTIAL` + `KEEP`) тексерілді.
  - `RatesScreen.kt` (негізгі/барлық валюталар `FilterChip`, бос іздеуге `EmptyView`, Light/Dark `@Preview`) және `ProfileScreen.kt` (`SharedFlow` арқылы «Сақталды» `Snackbar`, Light/Dark `@Preview`) жаңартылды.
  - Барлығы **16 JUnit тест** жазды/тексерді: `NetworkAndRetryTest.kt` (13 тест: `retryWithBackoff`, `NetworkRatesRepository`, `NetworkModule`, `RatesResponseDto`, `RatesSyncWorker`) және `ViewModelsTest.kt` (3 жаңа тест: `RatesViewModel` сүзгі/бос іздеу/24 сағ ескіру және `ProfileViewModel` `SharedFlow` оқиғасы) — `./gradlew testDebugUnitTest` (JDK 21) арқылы **30/30** тесттің жасыл өтуі расталды.
