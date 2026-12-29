# My Budget kz

**My Budget kz** — жеке қаржыны (кірістер, шығыстар, санаттар, валюта бағамдары және аналитика) мультивалютты есепке алуға арналған Android мобильді қолданбасы.

> Топтық жоба — **1-тақырып:** *Мультивалютты жеке қаржы есебі (Room дерекқоры, API арқылы валюта бағамдарын автоматты конвертациялау, `groupingBy` негізіндегі санаттық аналитика).*

---

## Негізгі мүмкіндіктер

- **Басты экран (`Басты`):** негізгі валютадағы (әдепкі **KZT ₸**) жалпы баланс, кіріс пен шығыс сомалары, операциялар тізімі, операцияны басып **өзгерту (Edit)**, өшіру және `Snackbar` арқылы **«Қайтару» (Undo)** мүмкіндігі.
- **Операция қосу (`+`):** кіріс/шығыс таңдау, соманы тексеру (`> 0`, бос орын мен үтірді таниды), валюта (`KZT`, `USD`, `EUR`, `RUB`, `CNY`, `GBP`, `TRY`, `KGS`, `UZS`, `AED`), санаттар (`FilterChip`) және ескертпе.
- **Аналитика (`Аналитика`):** «Осы ай / Барлық уақыт» сүзгісі, `groupingBy { ... }.fold(...)` арқылы санат бойынша шығыстар мен пайыздар (`LinearProgressIndicator`), сондай-ақ автоматты қаржылық кеңестер (ең көп шығыс санаты және жинақ үлесі).
- **Валюта бағамы және конвертер (`Бағам`):** `open.er-api.com` API-інен нақты бағамдарды жүктеу, `debounce(300)` іздеу, кірістірілген валюта конвертері, >24 сағат ескіру ескертуі және қолмен жаңарту.
- **Профиль және баптаулар (`Профиль`):** пайдаланушы аты мен негізгі валютаны `SharedPreferences` арқылы сақтау.
- **Offline-first (Интернетсіз жұмыс):** барлық операция мен валюта бағамы **Room** дерекқорында сақталады; интернет өшкенде қолданба құламайды, кэштелген деректерді және түсінікті қате хабарламасын («Қайталау» батырмасымен) көрсетеді.
- **Жарық және қараңғы тақырып:** жүйелік теманы қолдайды (`MyBudgetTheme` + `LocalMoneyColors`).

---

## Архитектура диаграммасы (MVVM + Offline-first)

```mermaid
flowchart TB
    subgraph UI["UI қабаты (Jetpack Compose + Material 3)"]
        W["WelcomeScreen (Барыс / Түлкі)"]
        H["HomeScreen (Басты)"]
        A["AddTransactionScreen (Калькулятор)"]
        AN["AnalyticsScreen (График + Күнтізбе)"]
        R["RatesScreen (Конвертер + Бағам)"]
        P["ProfileScreen (3 тіл + Стиль)"]
    end

    subgraph VM["ViewModel қабаты (StateFlow / SharedFlow / combine)"]
        VM1["HomeViewModel · AddTransactionViewModel"]
        VM2["AnalyticsViewModel · RatesViewModel · ProfileViewModel"]
    end

    subgraph DOM["Domain қабаты (Таза Kotlin)"]
        D1["Analytics (groupingBy + fold)"]
        D2["CurrencyConverter · SampleData"]
    end

    subgraph DATA["Data қабаты (Repository + Offline-first)"]
        REP1["OfflineTransactionRepository"]
        REP2["NetworkRatesRepository (retryWithBackoff)"]
        REP3["PrefsSettingsRepository"]
    end

    subgraph STORAGE["Дереккөздер (Room + API + WorkManager)"]
        DB[("Room SQLite (my_budget_kz.db)\n2 кесте: transactions, rates\nMIGRATION_1_2")]
        API["REST API (Retrofit + OkHttp + Gson)\nopen.er-api.com/v6/latest/USD"]
        PREFS[("SharedPreferences\nаты, валюта, тіл, маскот")]
        WM["WorkManager (RatesSyncWorker)\nәр 12 сағат сайын"]
    end

    UI --> VM
    VM --> DOM
    VM --> DATA
    REP1 --> DB
    REP2 --> DB
    REP2 --> API
    REP3 --> PREFS
    WM --> REP2
```

### Дерекқор құрылымы (Room v2 — 2 кесте)

```mermaid
erDiagram
    TRANSACTIONS {
        Long id PK
        Double amount
        String currency
        String type
        String category
        String note
        Long dateMillis
    }
    RATES {
        String code PK
        Double perUsd
        Long updatedAtMillis
    }
```

---

## Технологиялық стек және архитектура

Жоба **Kotlin / Android курсының 2–15 дәрістеріне** сәйкес жасалған:

| Қабат | Технологиялар мен тәсілдер |
|---|---|
| **UI** | Jetpack Compose, Material 3, Navigation Compose, `collectAsStateWithLifecycle()`, `@Preview` (жарық/қараңғы) |
| **Архитектура** | MVVM (`ViewModel` + `StateFlow` + `SharedFlow` + `sealed class UiState`), қолмен DI (`AppContainer` + `AppViewModelProvider`) |
| **Асинхрондылық** | Kotlin Coroutines (`viewModelScope`, `withTimeoutOrNull`, `retryWithBackoff`), Flow (`combine`, `debounce(300)`, `distinctUntilChanged`, `stateIn`) |
| **Дерекқор** | Room 2.6.1 (`MyBudgetDatabase` v2, `TransactionEntity`, `RateEntity`, `Converters`, `MIGRATION_1_2`) — **Offline-first** |
| **Желі** | OkHttp 4.12 (10 с таймаут, `HttpLoggingInterceptor`: debug `BODY` / release `NONE`), Retrofit 2.11 + Gson (`https://open.er-api.com/v6/latest/USD`) |
| **Фондық жұмыс** | WorkManager (`RatesSyncWorker` — 12 сағат сайын, `NetworkType.CONNECTED`, `BackoffPolicy.EXPONENTIAL`, `ExistingPeriodicWorkPolicy.KEEP`) |
| **Сапа және релиз** | `StrictMode` (debug), `LeakCanary 2.14` (debug), JUnit 4 + `kotlinx-coroutines-test` (`runTest`, `MainDispatcherRule`), R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) |

---

## Команда және рөлдер

| Қатысушы | GitHub | Жауапкершілік аймағы |
|---|---|---|
| **Бақытбек** | [`Cerik222`](https://github.com/Cerik222) | Room дерекқоры (`transactions`, `MIGRATION_1_2`), `OfflineTransactionRepository`, `Extensions`, Басты экран, Операция қосу экраны |
| **Нұрасыл** | [`tiderk2-source`](https://github.com/tiderk2-source) | Retrofit/OkHttp (`open.er-api.com`), `RateEntity`/`RateDao`, `Retry`, `NetworkRatesRepository`, Бағам экраны + `CurrencyPicker`, Профиль, `WorkManager`, желі тесттері |
| **Нұрдаулет** | [`Nurdau2499`](https://github.com/Nurdau2499) | `CurrencyConverter`, `Analytics` (`groupingBy` + қаржылық кеңестер), ортақ UI (`LoadingView`/`ErrorView`/`EmptyView`/`Labels`), тақырып және `@Preview`, сапа (LeakCanary, R8) және PDF-есеп |

---

## Жоба құрылымы

```text
app/src/main/java/kz/mybudget/
├── MyBudgetApp.kt              # Application: AppContainer, StrictMode (debug), WorkManager
├── MainActivity.kt             # Жалғыз Activity, MyBudgetTheme + MyBudgetNavHost
├── di/AppContainer.kt          # Қолмен DI (дерекқор және репозиторийлер)
├── domain/
│   ├── model/Models.kt         # Transaction, Category, CurrencyRate, AppError, RefreshResult
│   └── Analytics.kt            # CurrencyConverter, Analytics (groupingBy), қаржылық кеңестер
├── data/
│   ├── local/                  # MyBudgetDatabase (v2 + MIGRATION_1_2), Entity, DAO, Converters
│   ├── remote/                 # RatesApi, NetworkModule, RatesResponseDto
│   ├── mapper/Mappers.kt       # Dto <-> Entity <-> Domain мапперлері
│   └── repository/             # OfflineTransactionRepository, NetworkRatesRepository, PrefsSettingsRepository
├── util/
│   ├── Extensions.kt           # toAmountOrNull, formatMoney, toDateText, isValidCurrencyCode
│   └── Retry.kt                # retryWithBackoff (тек IOException, CancellationException жұтылмайды)
├── worker/RatesSyncWorker.kt   # Фондық бағам синхрондау (WorkManager)
└── ui/
    ├── AppViewModelProvider.kt # ViewModelProvider.Factory
    ├── navigation/             # 4 төменгі таб + операция қосу маршруты
    ├── theme/                  # MyBudgetTheme, LocalMoneyColors
    ├── components/CommonUi.kt  # LoadingView, ErrorView, EmptyView, CurrencyPicker, Labels
    ├── home/                   # HomeViewModel + HomeScreen
    ├── add/                    # AddTransactionViewModel + AddTransactionScreen
    ├── analytics/              # AnalyticsViewModel + AnalyticsScreen
    ├── rates/                  # RatesViewModel + RatesScreen (конвертер + бағамдар)
    └── profile/                # ProfileViewModel + ProfileScreen
```

---

## Тестілеу және релиз көрсеткіштері

- **Юнит-тесттер:** **30 / 30 тест сәтті өтті** (`./gradlew testDebugUnitTest`):
  - `NetworkAndRetryTest` — 13 тест (Retrofit/OkHttp баптауы, DTO парсинг, `HttpException`, `SocketTimeoutException`, `IOException`, `Retry`, `CancellationException` және `RatesSyncWorker` саясаты)
  - `DomainAndUtilsTest` — 7 тест (`CurrencyConverter`, `Analytics` + `groupingBy`, қаржылық кеңестер, мапперлер, `Extensions`)
  - `ViewModelsTest` — 10 тест (`HomeViewModel`, `AddTransactionViewModel` қосу/өңдеу/валидация, `AnalyticsViewModel`, `RatesViewModel` сүзгі + `debounce`, `ProfileViewModel` `SharedFlow` — Fake репозиторийлермен)
- **LeakCanary 2.14 (28.12.2026, Android 14 эмуляторы):** 0 application leak, 0 library leak: [скриншот](docs/screenshots/28_leakcanary.png)
- **Қорғау материалдары:** [docs/MyBudgetKz_Qorgau_Otchet.pdf](docs/MyBudgetKz_Qorgau_Otchet.pdf) · [docs/MyBudgetKz_Full_Report.pdf](docs/MyBudgetKz_Full_Report.pdf) · [docs/MyBudgetKz_Presentation.pdf](docs/MyBudgetKz_Presentation.pdf) · [docs/TEST_CHECKLIST.md](docs/TEST_CHECKLIST.md) · [docs/DEFENSE_20_QA.md](docs/DEFENSE_20_QA.md)
- **R8 релиз оңтайландыруы:**
  - Debug APK: **17.91 МБ**
  - Release APK (R8 `isMinifyEnabled = true`, `isShrinkResources = true`): **1.56 МБ**

---

## Іске қосу нұсқаулығы

1. Репозиторийді клондаңыз:
   ```bash
   git clone https://github.com/Cerik222/My-Budget-kz-app.git
   ```
2. **Android Studio** арқылы жоба папкасын ашып, Gradle Sync аяқталғанын күтіңіз *(Gradle JDK: **21**, `minSdk = 26`, `compileSdk = 34`)*.
3. Эмуляторды немесе Android құрылғыны таңдап **▶ Run** басыңыз.
4. Командалық жолдан тексеру:
   ```bash
   ./gradlew testDebugUnitTest      # Барлық 30 JUnit тестін іске қосу
   ./gradlew assembleDebug          # Debug APK жинау
   ./gradlew assembleRelease        # R8 Release APK жинау
   ```

Толық жоба есебінің негізі (оның ішінде ПМУА 007-26 бойынша ЖИ қолдану бөлімі): [docs/REPORT.md](docs/REPORT.md).
