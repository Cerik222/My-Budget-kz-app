# My Budget kz — Қорғауға дайын 20 сұрақ пен жауап (29 желтоқсан)

> Бұл құжатта комиссия жиі қоятын 20 сұрақ (код бойынша және 2–15 дәрістер теориясы бойынша) 3 қатысушыға бөлініп берілген. Әркім өз 7 сұрағын жатқа түсіндіріп, қалғандарын да қысқаша білуі керек.

---

## 1. Бақытбектің бөлімі (Room, DAO, Migration, StateFlow, Басты/Қосу/Өңдеу)

1. **Room SQLite-тан немен артық?**
   Room — SQLite үстіндегі кітапхана: SQL сұраныстарын компиляция кезінде тексереді, кесте жолдарын автоматты Kotlin объектісіне (`TransactionEntity`) айналдырады, `Flow` және `suspend` корутиндерін тікелей қолдайды.
2. **`@TypeConverter` (`Converters`) не үшін қажет?**
   SQLite тек қарапайым типтерді (`TEXT`, `INTEGER`, `REAL`) сақтайды, ал `TransactionType` және `Category` — `enum`. `@TypeConverter` оларды сақтағанда `.name` жолына, оқығанда `valueOf(...)` арқылы enum-ға айналдырады.
3. **Неге `observeAll()` `suspend` емес, ал `insert()`, `getById()`, `deleteById()` — `suspend`?**
   `observeAll()` `Flow<List<TransactionEntity>>` қайтарады — Room `Flow`-ды өзі фонода орындап, кесте өзгерген сайын экранға жаңа тізім жібереді. Ал `insert`/`getById`/`deleteById` — бір реттік операциялар, негізгі ағынды бұғаттамау үшін `suspend` болады.
4. **Неге `Migration(1, 2)` жаздыңдар, `fallbackToDestructiveMigration()` неге қолданбадыңдар?**
   `fallbackToDestructiveMigration()` дерекқор нұсқасы өскенде барлық кестені өшіріп, пайдаланушының операцияларын жоғалтады. `MIGRATION_1_2` бұрынғы `transactions` кестесін сақтап, жаңа `rates` кестесін қауіпсіз қосады.
5. **Операцияны өңдеу (Edit) Room-да қалай істейді?**
   Басты экранда операцияны басқанда `add?id={id}` маршрутымен `id` беріледі. `AddTransactionViewModel.loadForEdit(id)` `getById(id)` арқылы жазбаны жүктейді; сақтағанда сол `id` мен `dateMillis` сақталып, `OnConflictStrategy.REPLACE` арқылы дәл сол жол жаңартылады.
6. **`HomeViewModel`-де `combine(...)` және `WhileSubscribed(5_000)` не істейді?**
   `combine` үш ағынды (операциялар, валюта бағамдары, негізгі валюта) біріктіреді — кез келгені өзгерсе баланс автоматты қайта есептеледі. `WhileSubscribed(5_000)` экран бұрылғанда 5 секунд ішінде ағынды үзбейді, ал қолданба фонға кетсе ресурсты босатады.
7. **`Snackbar` «Қайтару» мен `Saved` оқиғасына неге `StateFlow` емес, `SharedFlow` қолдандыңдар?**
   `StateFlow` соңғы мәнді сақтайды, сондықтан экранды бұрғанда `Snackbar` қайта шығып кетер еді. `SharedFlow` (`replay = 0`) бір реттік оқиғаны тек бір рет жеткізеді.

---

## 2. Нұрасылдың бөлімі (OkHttp, Retrofit, Retry, Offline-first, WorkManager)

8. **OkHttp мен Retrofit арасындағы айырмашылық қандай?**
   OkHttp — төменгі деңгейлі HTTP клиент (10 с `connectTimeout`/`readTimeout`, `HttpLoggingInterceptor`). Retrofit — OkHttp үстіндегі қабат: `@GET("v6/latest/USD")` интерфейсін іске асырып, `GsonConverterFactory` арқылы JSON-ды `RatesResponseDto`-ға айналдырады.
9. **Неге `HttpLoggingInterceptor` деңгейі debug-та `BODY`, ал release-те `NONE`?**
   Даму кезінде сұраныс пен жауапты Logcat-та көру ыңғайлы, бірақ релизде логтау өнімділікті баяулатады және деректерді логқа шығарып қояды — сондықтан релизде `Level.NONE` қойылады.
10. **`IOException` мен `HttpException` айырмашылығы қандай және қайсысы қайталанады (retry)?**
    `IOException` — желі жоқ, байланыс үзілді немесе таймаут (`SocketTimeoutException`), мұны `retryWithBackoff` арқылы қайталауға болады. `HttpException` — сервер 4xx/5xx кодын қайтарды (мысалы 404/500), оны қайталаудың мәні жоқ, бірден `AppError.SERVER` беріледі.
11. **`CancellationException`-ды неге `catch` ішінде жұтуға болмайды?**
    Корутинаны тоқтату `CancellationException` арқылы жұмыс істейді (құрылымдық параллелизм). Оны жұтып қойсақ, экран жабылғанда корутин тоқтамай қалады, сондықтан `catch (e: CancellationException) { throw e }` жазамыз.
12. **Offline-first (Single Source of Truth) қолданбада қалай жүзеге асқан?**
    Экран (`RatesViewModel`) бағамдарды ТЕК Room-нан (`dao.observeAll()`) оқиды. Ал желілік `refresh()` серверден деректі алып, Room-ға жазады. Интернет өшсе де, бұрын кэштелген бағамдар экранда қалады және қолданба құламайды.
13. **Іздеуде `debounce(300)` және `distinctUntilChanged()` не үшін қолданылады?**
    `debounce(300)` пайдаланушы әріп терген сайын емес, 300 мс үзілістен кейін ғана іздеуді іске қосады. `distinctUntilChanged()` алдыңғымен бірдей сұранысты қайта өңдемейді.
14. **Фондық жаңартуға неге `Thread`/`Executor` емес, `WorkManager` таңдалды және `KEEP` не істейді?**
    `WorkManager` қолданба жабық болса да, `Constraints(NetworkType.CONNECTED)` шартымен (тек интернет барда) тапсырманың орындалуын кепілдейді. `ExistingPeriodicWorkPolicy.KEEP` қолданба қайта ашылғанда 12 сағаттық мерзімді жұмыстың көшірмесін жасамай, бұрынғысын сақтайды.

---

## 3. Нұрдаулеттің бөлімі (Analytics `groupingBy`, Compose, LeakCanary, StrictMode, R8, DI)

15. **Аналитикада `groupingBy { ... }.fold(0.0)` неге `groupBy`-дан тиімді?**
    `groupBy` әр санат үшін аралық `List` құрып жад жұмсайды. `groupingBy().fold(0.0)` аралық тізім жасамай, бір өтіп-ақ әр санаттың жалпы сомасын есептейді.
16. **Мультивалютты конвертация (`CurrencyConverter`) қалай жұмыс істейді?**
    API барлық бағамды USD-ге қатысты береді (`1 USD = perUsd`). Сондықтан `from` валютасын алдымен USD-ге (`amount / rates[from]`), сосын `to` валютасына (`* rates[to]`) аударамыз; бағам жоқ болса `null` қайтарып, `skippedCount`-ты арттырамыз.
17. **Compose-та `collectAsStateWithLifecycle()` мен `collectAsState()` айырмашылығы неде?**
    `collectAsStateWithLifecycle()` экран фонға кеткенде (`STOPPED`) ағынға жазылуды автоматты тоқтатып, батарея мен CPU үнемдейді; `collectAsState()` фонда да жинай береді.
18. **`LeakCanary` және `StrictMode` не үшін керек және неге тек debug-та қосылады?**
    `LeakCanary` жойылған Activity/ViewModel жадта қалып қойса (memory leak) heap dump жасап себебін көрсетеді; `StrictMode` негізгі ағындағы диск/желі операцияларын Logcat-қа шығарады. Релизде қолданбаны баяулатпау үшін `debugImplementation` және `if (BuildConfig.DEBUG)` арқылы тек debug-та қосылады.
19. **R8 не істейді және `proguard-rules.pro`-да `-keep` не үшін жазылған?**
    R8 үш жұмыс атқарады: пайдаланылмайтын кодты өшіреді (*shrink*), атауларды қысқартады (*obfuscate*), оңтайландырады (*optimize*) — нәтижесінде APK **17.95 МБ → 1.54 МБ** болды. Gson (DTO) мен Room (Entity, enum) өріс атауларына сүйенетіндіктен `-keep` ережелері оларды қорғайды.
20. **Неге Hilt емес, қолмен DI (`AppContainer`) және ViewModel тестінде Fake репозиторий қолдандыңдар?**
    Қолмен DI (`AppContainer` + `AppViewModelProvider`) 15-дәрісте өтілген және шағын жобаға артық күрделіліксіз жеткілікті. Тәуелділік конструктор арқылы интерфейс түрінде келгендіктен, тестте нақты Room/Retrofit орнына `FakeRepository` беріп, `runTest` + `MainDispatcherRule` арқылы эмуляторсыз-ақ 28 тестті тез тексереміз.
