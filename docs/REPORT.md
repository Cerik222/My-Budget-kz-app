# Есеп (PDF негізі): My Budget kz

- **Пән:** Android мобильді қолданба жасау (Kotlin)
- **Тақырып №1:** Мультивалютты жеке қаржы есебі (Room, API бағамдары, `groupingBy` аналитика)
- **GitHub сілтемесі:** https://github.com/Cerik222/My-Budget-kz-app
- **APK файлы:** `app/build/outputs/apk/release/app-release.apk` (R8 қосулы: **1.54 МБ**; debug APK: **17.91 МБ**)

## 1. Команда және рөлдер

| Қатысушы | GitHub | Жауапкершілік аймағы |
|---|---|---|
| Бақытбек | `Cerik222` | Room (`transactions`, `Migration 1→2`), `OfflineTransactionRepository`, `Extensions`, Басты экран, Операция қосу |
| Нұрасыл | `tiderk2-source` | Retrofit/OkHttp (`open.er-api.com`), `RateEntity`/`RateDao`, `Retry`, `NetworkRatesRepository`, `RatesScreen`, `CurrencyPicker`, Профиль, `WorkManager` |
| Нұрдаулет | `Nurdau2499` | `CurrencyConverter`, `Analytics` (`groupingBy`), ортақ UI (`LoadingView`/`ErrorView`/`EmptyView`/`Labels`), Аналитика экраны, `StrictMode`, `LeakCanary`, R8, PDF-есеп |

## 2. Архитектура және курс талаптарының орындалуы

- **MVVM + қолмен DI (`AppContainer` + `AppViewModelProvider`)** — 15-дәріс.
- **Offline-first / Single source of truth** — экрандар деректі тек Room-нан (`Flow`) оқиды; желі өшкенде қолданба құламайды, сақталған деректі және түсінікті қатені көрсетеді (13-дәріс).
- **Қате өңдеу:** `withTimeoutOrNull`, `retryWithBackoff` (тек `IOException`, `CancellationException` жұтылмайды), `HttpException` мен бос жауап бөлек өңделеді (10 және 13-дәріс).
- **Тестілеу:** JUnit + `kotlinx-coroutines-test` (`runTest`, `MainDispatcherRule`, Fake репозиторийлер).
- **Сапа:** `StrictMode` (debug), `LeakCanary 2.14` (debug), R8 release APK (`proguard-rules.pro`).

## 3. Сапа тексеруі (құрылғыда толтырылады)

- [ ] `docs/screenshots/leakcanary.png` — LeakCanary: 0 ағу
- [ ] `docs/screenshots/memory_profiler.png` — Android Studio Memory Profiler
- [ ] `docs/screenshots/database_inspector.png` — Room Database Inspector (`transactions`, `rates`)
- [ ] Cold start (Logcat `Displayed`, 5 рет орташа уақыт): ___ мс

## 4. ЖИ құралдарын қолдану (ПМУА 007-26 регламенті)

- **Қолданылған құралдар:** AI код көмекшісі (Google Antigravity / Gemini).
- **Қандай тапсырмалар үшін:** MVVM қаңқасын құру, Room/Retrofit/WorkManager шаблон кодын жазу, JUnit тесттерін дайындау, дәріс талаптарына сәйкестігін тексеру.
- **Команданың өз үлесі:** дәрістерге сай талаптарды тексеру, кодты қайта өңдеу және түсіну, Android Studio-да құрастыру, эмулятор/телефонда офлайн және LeakCanary тексерістерін өткізу, қорғауға дайындалу.
