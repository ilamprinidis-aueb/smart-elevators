# Σύστημα Δοκιμών & Αξιολόγησης (TS): Αρχιτεκτονική

> **Για την παρουσίαση:** πώς είναι χτισμένο το TS, ποια αρχεία και κλάσεις θα έχει,
> και πώς επικοινωνεί με τα υπόλοιπα υποσυστήματα.
>
> **Σχετικά έγγραφα:**
> - [`evaluation-protocol.md`](evaluation-protocol.md): *τι* μετράμε και *γιατί*, σε απλά λόγια.
> - [`evaluation-system-design.md`](evaluation-system-design.md): πρώτη πρόταση σχεδιασμού και λίστα ελέγχων συμμόρφωσης.
>
> **Κατάσταση:** ο σκελετός υλοποιήθηκε στο module [`evaluation-system/`](../evaluation-system/README.md). Μερικές κλάσεις του σχεδίου (π.χ. `CsvReport`, `ScenarioGenerator`) απομένουν.

---

## 1. Η θέση του TS στο σύστημα

```
                         ┌─────────────────────────────────┐
     scenarios/*.csv ──► │        TS (package evaluation)  │ ──► results/*.csv + κονσόλα
                         └──────┬───────────────────┬──────┘
                                │ REST (client)     │ REST (client)
            POST /central/requests                  GET /elevators/{id}/status
            PUT  /central/config                    POST /elevators/{id}/stops   (μόνο έλεγχος συμμόρφωσης)
            GET  /central/status
            GET  /central/metrics
                                │                   │
                     ┌──────────▼─────────┐  ┌──────▼──────────────────┐
                     │  Κεντρικό (CC)     │─►│  Ανελκυστήρες (EC) A, B…│
                     └──────────┬─────────┘  └─────────────────────────┘
                                │
                     ┌──────────▼─────────┐
                     │  Οθόνες ορόφων (UI)│   ← το TS ΔΕΝ μιλάει με το UI
                     └────────────────────┘
```

### Τρία βασικά σημεία

1. **Το TS είναι client, όχι server.** Αυτό σημαίνει ότι **ρωτάει** τα άλλα συστήματα και δεν περιμένει να του στείλουν αυτά.
   - Έτσι **δεν χρειάζεται καμία αλλαγή** στον κώδικα των άλλων ομάδων για να δουλέψει.
   - Η μόνη εξαίρεση είναι προαιρετική: ένα endpoint για ειδοποιήσεις από τους ανελκυστήρες (§6, ερώτημα Β).

2. **Το TS «παίζει τον ρόλο» του UI.** Στην πραγματικότητα ο επιβάτης πατάει κουμπί στην οθόνη του ορόφου και το UI στέλνει `POST /central/requests`.
   - Στη δοκιμή, το TS στέλνει **το ίδιο ακριβώς αίτημα**. Ο CC δεν ξεχωρίζει ποιος το έστειλε.
   - Έτσι δοκιμάζουμε τον CC και τους ανελκυστήρες με **ελεγχόμενη** και **επαναλήψιμη** κίνηση, κάτι που με ανθρώπους στις οθόνες δεν γίνεται.

3. **Το TS εξαρτάται μόνο από το `api-specification.md`.** Αυτό έχει δύο συνέπειες:
   - **Δεν κάνει κανένα `import`** από κώδικα άλλης ομάδας.
   - Μπορεί να τρέξει πάνω σε σύστημα **οποιασδήποτε** ομάδας του μαθήματος (δοκιμή διαλειτουργικότητας).

---

## 2. Επικοινωνία με τα υπόλοιπα συστήματα

### 2.1 Όλα τα endpoints που χρησιμοποιεί το TS

| Endpoint (spec) | Υποσύστημα | Πότε το καλεί το TS | Ποια κλάση | Τι κρατάμε από την απάντηση |
|---|---|---|---|---|
| `GET /api/v1/central/status` | CC | Στην αρχή κάθε εκτέλεσης | `CentralApi.status()` | `status` (πρέπει `OPERATIONAL`), `timestamp` |
| `PUT /api/v1/central/config` | CC | Πριν από κάθε σενάριο (στήνει κτίριο + reset metrics) | `CentralApi.configure(...)` | HTTP κωδικό |
| `POST /api/v1/central/requests` | CC | Για κάθε επιβάτη, τη στιγμή που ορίζει το σενάριο | `CentralApi.requestRide(...)` | `assignedElevator`, HTTP κωδικό, χρόνο απόκρισης |
| `GET /api/v1/central/metrics` | CC | Στο τέλος κάθε σεναρίου | `CentralApi.metrics()` | Τα 4 metrics, για σύγκριση με τα δικά μας |
| `GET /api/v1/elevators/{id}/status` | EC | Κάθε 1 sec για κάθε ανελκυστήρα (polling) | `ElevatorApi.status(id)` | `currentFloor`, `direction`, `doorState`, `nextStops`, `operatingState` |
| `POST /api/v1/elevators/{id}/stops` | EC | **Μόνο** στον έλεγχο συμμόρφωσης | `ElevatorApi.addStop(id, floor)` | HTTP κωδικό |

Τα `POST /elevators/{id}/message` και `POST /ui/{floor}/message` **δεν** τα χρησιμοποιεί το TS, γιατί κατά το spec τα στέλνει μόνο ο CC.

### 2.2 Τι χρειάζεται το TS από κάθε ομάδα

| Ομάδα | Τι πρέπει να υλοποιεί για να «αξιολογηθεί» |
|---|---|
| **CC** | Τα 4 endpoints της ενότητας 2 του spec, **με τα ονόματα πεδίων ακριβώς όπως στο spec** |
| **EC** | `GET /elevators/{id}/status` με όλα τα 7 πεδία. Το `POST /stops` ελέγχεται μόνο στη συμμόρφωση. |
| **UI** | Τίποτα. Το UI δεν συμμετέχει στη δοκιμή. |
| **Όλες** | Να τρέχουν σε γνωστές διευθύνσεις/ports, που δίνονται στο TS ως παράμετροι (§6, ερώτημα Ε) |

### 2.3 Πώς δίνουμε στο TS τις διευθύνσεις

Επειδή το spec δεν ορίζει ports, οι διευθύνσεις **δεν είναι γραμμένες μέσα στον κώδικα**. Δίνονται από τη γραμμή εντολών:

```bash
java -jar evaluation-system/target/evaluation-system.jar \
     --cc http://localhost:8080 \
     --elevators A=http://localhost:8081,B=http://localhost:8082 \
     --mode evaluate \
     --scenario scenarios/up-peak.csv
```

Έτσι για να δοκιμάσουμε το σύστημα μιας άλλης ομάδας **αλλάζουμε μόνο τις διευθύνσεις**, όχι κώδικα.

---

## 3. Αρχιτεκτονική σε επίπεδα (layers)

Ο κώδικας οργανώνεται σε **επίπεδα**. Κάθε επίπεδο χρησιμοποιεί **μόνο** τα επίπεδα που βρίσκονται από κάτω του.

```
 ┌─────────────────────────────────────────────────────────────────┐
 │ 1. Είσοδος          EvaluationMain, RunConfig                   │  «τι ζήτησε ο χρήστης;»
 ├─────────────────────────────────────────────────────────────────┤
 │ 2. Λειτουργίες      ConformanceSuite          ScenarioRunner     │  «τι βήματα κάνουμε;»
 ├─────────────────────────────────────────────────────────────────┤
 │ 3. Λογική           scenario/   run/ (παρατήρηση)   metrics/     │  «τι σημαίνουν τα δεδομένα;»
 │                     report/                                     │
 ├─────────────────────────────────────────────────────────────────┤
 │ 4. Επικοινωνία      CentralApi   ElevatorApi   HttpJson          │  «πώς μιλάμε στο δίκτυο;»
 ├─────────────────────────────────────────────────────────────────┤
 │ 5. Δεδομένα (DTOs)  api/  records ίδια με το spec               │  «πώς μοιάζει το JSON;»
 └─────────────────────────────────────────────────────────────────┘
```

**Γιατί επίπεδα;**
- **Αλλαγές σε ένα μόνο σημείο.** Αν αλλάξει ένα όνομα πεδίου στο spec, αλλάζουμε **μόνο** το επίπεδο 5, γιατί τα υπόλοιπα δεν βλέπουν JSON.
- **Ευκολότερα tests.** Η λογική (επίπεδο 3) δεν ξέρει τι είναι το HTTP, οπότε τη δοκιμάζουμε με απλά δεδομένα, χωρίς servers.
- **Παράλληλη δουλειά.** Δύο άτομα δουλεύουν σε διαφορετικά επίπεδα χωρίς να «πατάνε» το ένα το άλλο.

---

## 4. Αρχεία και κλάσεις

### 4.1 Δομή φακέλων

```
evaluation-system/src/main/java/evaluation/
├── EvaluationMain.java
├── config/
│   ├── RunConfig.java
│   └── Mode.java
├── api/                          ← DTOs (Java records), ένα προς ένα με το spec
│   ├── RideRequest.java          RideResponse.java
│   ├── ConfigRequest.java        StatusOnlyResponse.java
│   ├── CentralStatus.java        CentralMetrics.java
│   ├── StopRequest.java          ElevatorStatus.java
│   └── ApiResult.java
├── client/
│   ├── HttpJson.java
│   ├── CentralApi.java
│   └── ElevatorApi.java
├── conformance/
│   ├── Check.java                CheckResult.java
│   ├── CentralChecks.java        ElevatorChecks.java
│   └── ConformanceSuite.java
├── scenario/
│   ├── Passenger.java            Scenario.java
│   ├── ScenarioReader.java
│   └── ScenarioGenerator.java
├── run/
│   ├── ScenarioRunner.java
│   ├── ElevatorPoller.java       Snapshot.java
│   ├── TripTracker.java          Trip.java
├── metrics/
│   ├── MetricsCalculator.java    RunMetrics.java
└── report/
    ├── ConsoleReport.java
    └── CsvReport.java

src/test/java/evaluation/         ← tests για τον ΔΙΚΟ μας κώδικα
├── fake/
│   ├── FakeCentralServer.java    ← ψεύτικος CC
│   └── FakeElevatorServer.java   ← ψεύτικος ανελκυστήρας
└── ... ένα test ανά κλάση λογικής

scenarios/                        ← up-peak.csv, down-peak.csv, inter-floor.csv, edge-cases.csv, stress.csv
results/                          ← αποτελέσματα εκτελέσεων (δεν ανεβαίνουν στο git)
```

### 4.2 Κατάλογος κλάσεων

#### Επίπεδο 1: Είσοδος

| Κλάση | Ευθύνη | Βασικά μέλη |
|---|---|---|
| `EvaluationMain` | Σημείο εκκίνησης: διαβάζει παραμέτρους, ξεκινά τη σωστή λειτουργία, τυπώνει αποτέλεσμα | `main(String[] args)` |
| `RunConfig` (record) | Όλες οι ρυθμίσεις μιας εκτέλεσης | `ccUrl`, `Map<String,String> elevatorUrls`, `Mode mode`, `Path scenarioFile`, `int repetitions`, `Duration timeout`; `static RunConfig parse(String[] args)` |
| `Mode` (enum) | Ποια λειτουργία τρέχει | `CONFORMANCE`, `EVALUATE` |

#### Επίπεδο 5: Δεδομένα (`api/`)

Κάθε record αντιστοιχεί **ακριβώς** σε ένα JSON του spec. Ο Jackson μετατρέπει αυτόματα JSON ↔ record.

| Record | JSON του spec | Πεδία |
|---|---|---|
| `RideRequest` | σώμα `POST /central/requests` | `int sourceFloor, int destinationFloor` |
| `RideResponse` | απάντηση του παραπάνω | `int status, String assignedElevator` |
| `ConfigRequest` | σώμα `PUT /central/config` | `int totalElevators, int totalFloors` |
| `StatusOnlyResponse` | κάθε απάντηση `{"status": 200}` | `int status` |
| `CentralStatus` | `GET /central/status` | `String status, int timestamp` |
| `CentralMetrics` | `GET /central/metrics` | `int averageWaitTimeSeconds, int averageJourneyTimeSeconds, int maxWaitTimeSeconds, int overloadedRejections` |
| `StopRequest` | σώμα `POST /elevators/{id}/stops` | `int sourceFloor, int destinationFloor` |
| `ElevatorStatus` | `GET /elevators/{id}/status` | `String elevatorId, operatingState, int currentFloor, String direction, doorState, float currentWeightKg, int[] nextStops` |
| `ApiResult<T>` | *(δικό μας)* το «φάκελο» κάθε απάντησης | `int httpCode, T body, String rawBody, long latencyMs` |

**Γιατί `ApiResult` και όχι απλώς το record;** Ο έλεγχος συμμόρφωσης χρειάζεται τρία πράγματα ακόμα:
- τον **HTTP κωδικό** (π.χ. ήρθε `400` ή `500`;),
- το **ακατέργαστο κείμενο** (`rawBody`), για να δούμε αν λείπει κάποιο πεδίο,
- τον **χρόνο απόκρισης**.

Αν κρατούσαμε μόνο το record, αυτές οι πληροφορίες θα χάνονταν.

#### Επίπεδο 4: Επικοινωνία (`client/`)

| Κλάση | Ευθύνη | Βασικές μέθοδοι |
|---|---|---|
| `HttpJson` | Η **μόνη** κλάση που ξέρει HTTP και JSON. Στέλνει αίτημα, μετράει χρόνο, μετατρέπει την απάντηση. Χρησιμοποιεί `java.net.http.HttpClient` και Jackson. | `<T> ApiResult<T> get(String url, Class<T> type)`, `<T> ApiResult<T> post(String url, Object body, Class<T> type)`, `put(...)`, `postRaw(String url, String json)` (για χαλασμένο JSON στον έλεγχο) |
| `CentralApi` | Μία μέθοδος ανά endpoint του CC | `status()`, `configure(int elevators, int floors)`, `requestRide(int from, int to)`, `metrics()` |
| `ElevatorApi` | Μία μέθοδος ανά endpoint του EC. Ξέρει τη διεύθυνση κάθε ανελκυστήρα. | `status(String id)`, `addStop(String id, int floor)`, `Set<String> ids()` |

#### Επίπεδο 3: Λογική

**`scenario/`: τι θα συμβεί**

| Κλάση | Ευθύνη | Βασικά μέλη |
|---|---|---|
| `Passenger` (record) | Ένας επιβάτης του σεναρίου | `int id, int timeS, int source, int destination` |
| `Scenario` (record) | Ένα ολόκληρο σενάριο | `String name, int elevators, int floors, List<Passenger> passengers` |
| `ScenarioReader` | Διαβάζει ένα CSV και φτιάχνει `Scenario`. Αν το αρχείο έχει λάθος, λέει σε ποια γραμμή. | `static Scenario read(Path file)` |
| `ScenarioGenerator` | Φτιάχνει σενάρια up-peak, down-peak κ.λπ. με σταθερό `seed` | `upPeak(int passengers, long seed)`, `downPeak(...)`, `interFloor(...)`, `write(Scenario, Path)` |

**`run/`: τι παρατηρήσαμε**

| Κλάση | Ευθύνη | Βασικά μέλη |
|---|---|---|
| `Snapshot` (record) | Μία «φωτογραφία» ενός ανελκυστήρα μια συγκεκριμένη στιγμή | `long timeMs, ElevatorStatus status` |
| `ElevatorPoller` | Σε **δικό του thread**, ρωτάει κάθε 1 sec όλους τους ανελκυστήρες και δίνει τα snapshots στον `TripTracker` | `start()`, `stop()`. Χρησιμοποιεί `ScheduledExecutorService`. |
| `Trip` | Η «ιστορία» ενός επιβάτη | `Passenger passenger, String assignedElevator, long t0 (αίτημα), Long t1 (μπήκε), Long t2 (έφτασε), int httpCode, long latencyMs` |
| `TripTracker` | **Συμπεραίνει** πότε μπήκε και πότε έφτασε κάθε επιβάτης: όταν ο ανελκυστήρας του ανοίγει πόρτες στον όροφο αφετηρίας ή προορισμού του | `register(Trip)`, `onSnapshot(Snapshot)`, `allArrived()`, `List<Trip> trips()` |
| `ScenarioRunner` | Ο «μαέστρος» της λειτουργίας `evaluate`: εκτελεί τα βήματα 1–8 του πρωτοκόλλου | `RunMetrics run(Scenario)` |

**`metrics/`: τι σημαίνουν οι αριθμοί**

| Κλάση | Ευθύνη | Βασικά μέλη |
|---|---|---|
| `RunMetrics` (record) | Όλα τα αποτελέσματα μιας εκτέλεσης | μέση/μέγιστη αναμονή, μέση διαδρομή, ανεξυπηρέτητοι, απορρίψεις, κατανομή ανά ανελκυστήρα, χρόνος απόκρισης API, **και** τα metrics του CC για σύγκριση |
| `MetricsCalculator` | Υπολογίζει τα `RunMetrics` από τα `Trip`. Είναι καθαρή λογική, χωρίς δίκτυο, άρα δοκιμάζεται εύκολα. | `static RunMetrics compute(List<Trip>, CentralMetrics fromCc)`, `average(List<RunMetrics>)` για τις επαναλήψεις |

**`conformance/`: τηρείται το spec;**

| Κλάση | Ευθύνη | Βασικά μέλη |
|---|---|---|
| `Check` (interface) | Ένας έλεγχος | `String id()` (π.χ. `"C4"`), `String description()`, `CheckResult run()` |
| `CheckResult` (record) | Αποτέλεσμα ελέγχου | `String id, boolean passed, String message` (π.χ. *«περίμενα 400, ήρθε 500»*) |
| `CentralChecks` | Οι έλεγχοι C1–C7 για τον CC | `List<Check> all(CentralApi)` |
| `ElevatorChecks` | Οι έλεγχοι E1–E3 για κάθε ανελκυστήρα | `List<Check> all(ElevatorApi)` |
| `ConformanceSuite` | Τρέχει όλους τους ελέγχους και μαζεύει αποτελέσματα | `List<CheckResult> runAll()` |

**`report/`: πώς τα δείχνουμε**

| Κλάση | Ευθύνη |
|---|---|
| `ConsoleReport` | Τυπώνει ευανάγνωστο πίνακα στην κονσόλα (✅/❌ ή metrics) |
| `CsvReport` | Σώζει τα αποτελέσματα στο `results/<σενάριο>-<ημερομηνία>.csv`, ώστε να ανοίγουν στο Excel και να γίνονται γραφήματα για την αναφορά |

### 4.3 Ποιος χρησιμοποιεί ποιον

```
EvaluationMain
   ├─► RunConfig.parse(args)
   ├─► [CONFORMANCE] ConformanceSuite ─► CentralChecks / ElevatorChecks ─► CentralApi / ElevatorApi ─► HttpJson
   │                     └─► ConsoleReport
   └─► [EVALUATE]    ScenarioReader ─► Scenario
                     ScenarioRunner ─┬─► CentralApi ───────────────┐
                                     ├─► ElevatorPoller ─► ElevatorApi ─► HttpJson
                                     ├─► TripTracker ◄── Snapshot   │
                                     └─► MetricsCalculator ─► RunMetrics
                     ConsoleReport, CsvReport ◄── RunMetrics
```

Τα βέλη δείχνουν **πάντα προς τα κάτω**: καμία κλάση χαμηλού επιπέδου δεν ξέρει για κλάση υψηλότερου. Αυτό μας επιτρέπει να αλλάζουμε τα πάνω επίπεδα χωρίς να χαλάμε τα κάτω.

---

## 5. Μια εκτέλεση `evaluate` βήμα βήμα (ποια κλάση κάνει τι)

```
 ScenarioRunner          CentralApi / ElevatorApi         CC          EC (A, B…)
      │  1. status()  ─────────────►  GET /central/status ──►│
      │  2. configure(4, 20) ──────►  PUT /central/config ──►│  (reset metrics)
      │  3. poller.start() ───────────────────────────────────────────►│ GET /status κάθε 1 sec
      │  4. για κάθε Passenger, όταν έρθει το timeS:                    │
      │       requestRide(0, 12) ──►  POST /central/requests ►│          │
      │       ◄── assignedElevator "B"                        │─────────►│ (ο CC στέλνει /stops)
      │       tracker.register(Trip)                                     │
      │  5. tracker.onSnapshot(...) ◄── ElevatorPoller ◄─────────────────│
      │       «ο B άνοιξε πόρτες στο 0 → ο επιβάτης μπήκε (t₁)»           │
      │       «ο B άνοιξε πόρτες στο 12 → ο επιβάτης έφτασε (t₂)»         │
      │  6. περιμένει tracker.allArrived() ή timeout                     │
      │  7. metrics() ─────────────►  GET /central/metrics ─►│
      │     MetricsCalculator.compute(trips, ccMetrics)
      │  8. ConsoleReport / CsvReport
```

**Δύο threads τρέχουν ταυτόχρονα:**
- το **κύριο** στέλνει επιβάτες,
- ο **`ElevatorPoller`** παρακολουθεί τους ανελκυστήρες.

Μοιράζονται τον `TripTracker`, οπότε οι μέθοδοί του πρέπει να είναι **thread-safe**, δηλαδή να μην μπερδεύονται όταν καλούνται ταυτόχρονα από δύο threads, π.χ. με `synchronized`.

---

## 6. Πώς δοκιμάζουμε το ίδιο το TS

Ένα εργαλείο δοκιμών πρέπει να είναι **το ίδιο σωστό**. Αν το TS έχει bug, θα «κατηγορήσει» άδικα μια άλλη ομάδα.

| Τι | Πώς |
|---|---|
| Λογική (`ScenarioReader`, `TripTracker`, `MetricsCalculator`) | Απλά unit tests με JUnit, χωρίς δίκτυο. Π.χ. «δίνω 3 trips με γνωστούς χρόνους, περιμένω μέση αναμονή 10». |
| Επικοινωνία (`CentralApi`, `ElevatorApi`) | **Ψεύτικοι servers** (`FakeCentralServer`, `FakeElevatorServer`) με `com.sun.net.httpserver`. Απαντούν όπως ορίζει το spec ή **σκόπιμα λάθος**, για να δούμε ότι οι έλεγχοι συμμόρφωσης το πιάνουν. |
| Ολόκληρη εκτέλεση | `ScenarioRunner` πάνω στους ψεύτικους servers με ένα μικρό σενάριο 3 επιβατών |

**Γιατί ψεύτικοι servers;** Για να **μην περιμένουμε** να τελειώσουν οι άλλες ομάδες. Μπορούμε να χτίσουμε και να δοκιμάσουμε όλο το TS από σήμερα.

---

## 7. Τεχνολογίες

Όλες υπάρχουν ήδη στο project, οπότε **δεν προστίθεται καμία νέα εξάρτηση στο `pom.xml`**.

| Τεχνολογία | Για ποιο σκοπό |
|---|---|
| `java.net.http.HttpClient` (Java 21) | Αιτήματα REST προς CC/EC |
| Jackson (`jackson-databind`, ήδη στο `pom.xml`) | JSON ↔ Java records |
| Java `record` | DTOs και αποτελέσματα: σύντομα και αμετάβλητα |
| `ScheduledExecutorService` | Το polling κάθε 1 sec σε ξεχωριστό thread |
| `com.sun.net.httpserver.HttpServer` | Ψεύτικοι servers στα tests (ο ίδιος που χρησιμοποιούν ήδη και οι ανελκυστήρες) |
| JUnit 4 (ήδη στο `pom.xml`) | Tests για τον κώδικα του TS |

---

## 8. Σειρά υλοποίησης και μοιρασιά δουλειάς (πρόταση)

Η αρχιτεκτονική σε επίπεδα επιτρέπει **δύο παράλληλες γραμμές εργασίας** που συναντιούνται στο τέλος:

| Φάση | Γραμμή 1: επικοινωνία & συμμόρφωση | Γραμμή 2: σενάρια & μετρήσεις |
|---|---|---|
| 1 | `api/` (DTOs), `HttpJson` | `Passenger`, `Scenario`, `ScenarioReader` + αρχεία `scenarios/` |
| 2 | `CentralApi`, `ElevatorApi`, ψεύτικοι servers | `Trip`, `TripTracker`, `MetricsCalculator` (με unit tests) |
| 3 | `conformance/` (C1–C7, E1–E3) + `ConsoleReport` | `ScenarioGenerator`, `CsvReport` |
| 4 | **Μαζί:** `ElevatorPoller`, `ScenarioRunner`, `EvaluationMain` | |

Κάθε φάση γίνεται σε **δικό της branch** με **Pull Request** προς το `main`.

**Ορόσημο 02/12:** παρουσίαση του πρωτοκόλλου και αυτής της αρχιτεκτονικής. Για την παρουσίαση δεν απαιτείται κώδικας.

---

## 9. Ανοιχτά ερωτήματα που επηρεάζουν την αρχιτεκτονική

| # | Ερώτημα | Επίδραση αν η απάντηση είναι «ναι» |
|---|---|---|
| Α | Ο χρόνος διαδρομής μετράει από t₀ (πάτημα κουμπιού) ή από t₁ (επιβίβαση); | Αλλάζει **μία γραμμή** στον `MetricsCalculator` |
| Β | Ειδοποιήσεις (push) από τους ανελκυστήρες προς το TS; | Νέα κλάση `EventServer` + endpoint στο spec. Ο `TripTracker` δέχεται γεγονότα αντί για snapshots, ενώ οι υπόλοιπες κλάσεις μένουν ίδιες. |
| Γ | Αν αποτύχει η συμμόρφωση, τρέχουμε σενάρια; | Παράμετρος `--strict` στο `RunConfig` |
| Δ | Αλγόριθμος αναφοράς (baseline); | Ένας απλός «ψεύτικος CC» με αλγόριθμο «πλησιέστερος ανελκυστήρας» που τρέχει στη θέση του πραγματικού CC. Βασίζεται στον `FakeCentralServer` που φτιάχνουμε ήδη για τα tests. |
| Ε | Ports κάθε υποσυστήματος | Καμία αλλαγή στον κώδικα, γιατί οι διευθύνσεις δίνονται ως παράμετροι |
| ΣΤ | `timeScale` (επιτάχυνση χρόνου) στο `/central/config`; | Νέο πεδίο στο `ConfigRequest`. Ο `ScenarioRunner` διαιρεί τους χρόνους. |
