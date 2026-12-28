# My Budget kz — Қорғау презентациясы (9 слайд, 5–7 минут)

> **Қорғау күні:** 29 желтоқсан 2026 · **Регламент:** 5–7 минут (әр слайд ~35–45 секунд)  
> **Команда:** Бақытбек (`Cerik222`), Нұрасыл (`tiderk2-source`), Нұрдаулет (`Nurdau2499`)  
> **Спикерлер бөлінісі:**  
> - **Бақытбек:** Слайд 1, 4, 5 (Басты / Қосу-Өңдеу)  
> - **Нұрасыл:** Слайд 2, 3, 5 (Бағам / Профиль)  
> - **Нұрдаулет:** Слайд 5 (Аналитика), 6, 7, 8, 9  
> **Қорғау сұрақтарына дайындық:** [docs/DEFENSE_20_QA.md](DEFENSE_20_QA.md)

---

## Слайд 1 — Тақырып
- **Спикер:** Бақытбек (`Cerik222`) · *~25 сек*
- **Слайд мәтіні:**
  - **My Budget kz** — Мультивалютты жеке қаржы есебі
  - Пән: Android мобильді қолданба жасау (Kotlin, Jetpack Compose) · **1-тақырып**
  - Команда: **Бақытбек** (`Cerik222`), **Нұрасыл** (`tiderk2-source`), **Нұрдаулет** (`Nurdau2499`)
  - GitHub: `https://github.com/Cerik222/My-Budget-kz-app` · Пакет: `kz.mybudget`
- **Сөз:** «Сәлеметсіздер ме! Біз 1-тақырып бойынша **My Budget kz** — мультивалютты, интернетсіз де жұмыс істейтін қазақша жеке қаржы қолданбасын жасадық.»

---

## Слайд 2 — Мәселе және шешім
- **Спикер:** Нұрасыл (`tiderk2-source`) · *~35 сек*
- **Слайд мәтіні:**
  - **Мәселе:**
    - Күнделікті шығын KZT-мен, ал онлайн төлем мен жинақ USD/EUR/RUB-пен жүргізіледі — ортақ балансты қолмен есептеу қолайсыз.
    - Көп қолданба интернетсіз ашылмайды және қазақ тілінде интерфейс жоқ.
  - **Шешім (My Budget kz):**
    - `open.er-api.com` API-інен нақты бағамдарды алып, 10 негізгі валютаны автоматты конвертациялау.
    - **Offline-first:** барлық операция мен кэштелген бағам Room дерекқорында сақталады.
    - 100% қазақша интерфейс, `groupingBy` санаттық аналитика және қаржылық кеңестер.

---

## Слайд 3 — Технологиялық стек (тек 2–15 дәрістер)
- **Спикер:** Нұрасыл (`tiderk2-source`) · *~40 сек*
- **Слайд мәтіні:**
  - **Kotlin (2–4 дәрістер):** `sealed class`, `enum`, `Extensions`, `groupingBy { ... }.fold(0.0)`
  - **UI (11-дәріс):** Jetpack Compose, Material 3 (`Card`, `FilterChip`, `LinearProgressIndicator`, `Snackbar`), Navigation Compose, Light/Dark/`320dp` `@Preview`
  - **Асинхрондылық және күй (9, 12, 15-дәрістер):** Coroutines, `StateFlow`, `SharedFlow`, `combine`, `debounce(300)`, `stateIn(WhileSubscribed(5000))`
  - **Дерекқор және желі (7, 8, 10, 13-дәрістер):** Room v2 (`MIGRATION_1_2`), OkHttp + Retrofit + Gson, `retryWithBackoff`, WorkManager (`RatesSyncWorker`, 12 сағ)
  - **Сапа және релиз (14–15 дәрістер):** қолмен DI (`AppContainer`), `StrictMode` (debug), `LeakCanary 2.14` (debug), JUnit + `runTest`, R8 (`proguard-rules.pro`)
  - *Курсқа кірмейтін Hilt, Koin, RxJava, күрделі Canvas қолданылмаған.*

---

## Слайд 4 — Архитектура: MVVM + Offline-first
- **Спикер:** Бақытбек (`Cerik222`) · *~45 сек*
- **Слайд схемасы:**
  ```text
  Compose UI (collectAsStateWithLifecycle + SnackbarHost)
        ▲
        │ StateFlow<UiState> (sealed class) + SharedFlow (бір реттік оқиғалар)
  ViewModel (Home, Add/Edit, Analytics, Rates, Profile)
        ▲
        │ Repository интерфейстері (AppContainer — қолмен DI)
  OfflineTransactionRepository ──▶ Room (transactions, CRUD + getById)
  NetworkRatesRepository ────────▶ Room (rates — Single Source of Truth) ◀── Retrofit + Retry
  PrefsSettingsRepository ───────▶ SharedPreferences (негізгі валюта, ат)
  ```
- **Негізгі ой:** Экрандар желіге тікелей шықпайды — тек Room `Flow`-ын бақылайды. Желі қателері (`IOException`, таймаут, `HttpException`, бос жауап) `AppError`-ға айналып, `SharedFlow` арқылы түсінікті қазақша хабарламамен көрсетіледі.

---

## Слайд 5 — Қолданбаның 5 экраны (нақты скриншоттар)
- **Спикерлер:** Бақытбек (1–2), Нұрдаулет (3), Нұрасыл (4–5) · *~60 сек*
- **Слайд визуалы (`docs/screenshots/`):**
  1. **Басты экран** (`docs/screenshots/screen_1_home.png`): баланс, кіріс/шығыс, тізім, өңдеу (**Edit**), өшіру + `Snackbar` **«Қайтару»**.
  2. **Операция қосу / өңдеу** (`docs/screenshots/screen_2_add.png`): кіріс/шығыс, сома валидациясы (`> 0`), валюта, санаттар (`FilterChip`), «Сақтау» / «Жаңарту».
  3. **Аналитика** (`docs/screenshots/screen_3_analytics.png`): «Осы ай / Барлық уақыт», `groupingBy` санат үлестері (`LinearProgressIndicator`), «Қаржылық кеңестер» (`AnalyticsInsightCard`).
  4. **Валюта бағамы** (`docs/screenshots/screen_4_rates.png`): API бағамдары, «Негізгі / Барлығы» `FilterChip`, `debounce(300)` іздеу, конвертер + ауыстыру (`⇄`).
  5. **Профиль** (`docs/screenshots/screen_5_profile.png`): пайдаланушы аты, негізгі валютаны таңдау, `SharedFlow` «Сақталды» `Snackbar`.

---

## Слайд 6 — Тестілеу (30 / 30 JUnit) және R8 Release APK
- **Спикер:** Нұрдаулет (`Nurdau2499`) · *~45 сек*
- **Слайд мәтіні:**
  - **Автоматты JUnit тесттер (`./gradlew testDebugUnitTest`): 30 / 30 жасыл (0 ескерту):**
    - `NetworkAndRetryTest` (**13 тест**): `HttpException`, `SocketTimeoutException`, `IOException`, `retryWithBackoff`, `CancellationException`, DTO парсинг, `NetworkModule`, `RatesSyncWorker`.
    - `DomainAndUtilsTest` (**7 тест**): `CurrencyConverter`, `Analytics` (`groupingBy`), қаржылық кеңестер, мапперлер, `Extensions`.
    - `ViewModelsTest` (**10 тест**): `HomeViewModel`, `AddTransactionViewModel` (қосу + Edit + валидация), `AnalyticsViewModel`, `RatesViewModel` (`debounce` + `FilterChip`), `ProfileViewModel` (`SharedFlow` `Snackbar`) — Fake репозиторийлер + `runTest`.
  - **R8 Release оңтайландыруы (`isMinifyEnabled = true`, `isShrinkResources = true`):**
    - **Debug APK:** `17.95 МБ`
    - **Release APK (R8):** **`1.54 МБ`** — **91.4%-ға (11.6 есе) кішірейді!**
    - `proguard-rules.pro`: Gson DTO, Room Entity және domain `enum` `-keep` арқылы қорғалған.

---

## Слайд 7 — Сапа тексеруі: StrictMode, LeakCanary және Өнімділік
- **Спикер:** Нұрдаулет (`Nurdau2499`) · *~40 сек*
- **Слайд мәтіні:**
  - **`StrictMode` (`MyBudgetApp.kt`):** тек `BuildConfig.DEBUG` ішінде (`detectDiskReads`, `detectDiskWrites`, `detectNetwork`, `penaltyLog`).
  - **`LeakCanary 2.14` (`debugImplementation`):** 5 экран мен экран бұрудан кейін **0 жад ағуы** (`docs/screenshots/leakcanary.png`).
  - **`Memory Profiler`:** жад қолданысы тұрақты, GC-ден кейін өсіп кетпейді (`docs/screenshots/memory_profiler.png`).
  - **Cold Start (Logcat `Displayed`):** 5 реттік өлшем орташасы `< 1000 мс` (`docs/REPORT.md`).
  - **Офлайн тексеріс:** Ұшақ режимінде құламайды, барлық операция мен сақталған бағамдар Room-нан көрінеді.

---

## Слайд 8 — Команда рөлдері, PR тарихы және ПМУА 007-26
- **Спикер:** Нұрдаулет (`Nurdau2499`) · *~40 сек*
- **Слайд мәтіні:**
  - **Бақытбек (`Cerik222`):** Room v2 (`MIGRATION_1_2`), `OfflineTransactionRepository`, `Extensions`, Басты экран (Undo), Операция қосу + Өңдеу (Edit, PR #5), PDF-есеп және 20 сұрақ-жауап.
  - **Нұрасыл (`tiderk2-source`):** Retrofit/OkHttp/Gson, `RateEntity`/`RateDao`, `retryWithBackoff`, `NetworkRatesRepository`, Бағам (`FilterChip` + Конвертер), Профиль (`SharedFlow` `Snackbar`), `WorkManager`, 16 тест (PR #1, PR #6, PR #7).
  - **Нұрдаулет (`Nurdau2499`):** `CurrencyConverter`, `Analytics` (`groupingBy` + кеңестер, PR #2), `CommonUi` + Light/Dark/`320dp` `@Preview` (PR #3), `StrictMode`, R8 + `REPORT.md` (PR #4), QA чек-лист және презентация (PR #8).
  - **ЖИ құралдарын қолдану (ПМУА 007-26):** AI көмекшісі шаблон код пен тест құрылымына қолданылды; команда кодты 2–15 дәріс талаптарына сай қайта өңдеп (`Canvas`/Hilt-сіз), **30/30 тестін**, эмулятор және R8 тексерістерін өзі орындады.

---

## Слайд 9 — Қорытынды
- **Спикер:** Нұрдаулет (`Nurdau2499`) · *~30 сек*
- **Слайд мәтіні:**
  - **Қол жеткізілген нәтиже:** 1-тақырып талаптарына 100% сай, offline-first, **30 / 30 JUnit тесті** бар, R8 арқылы **`1.54 МБ`** Release APK жиналатын **My Budget kz** қолданбасы дайын.
  - **Дамыту бағыттары:** айлық бюджет лимиті мен хабарламалар, CSV/PDF экспорт, көп тілді қолдау (KZ / RU / EN).
  - **Сілтемелер:** GitHub (`Cerik222/My-Budget-kz-app`) · Release APK (`1.54 МБ`) · PDF-есеп (`docs/MyBudgetKz_Full_Report.pdf`).
  - *«Назарларыңызға рақмет! Сұрақтарыңызға жауап беруге дайынбыз.»*
