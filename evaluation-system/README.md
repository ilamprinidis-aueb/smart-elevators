# Σύστημα Δοκιμών & Αξιολόγησης (TS)

Ξεχωριστό Maven module που δοκιμάζει το σύστημα ανελκυστήρων **«απ' έξω»**, μόνο μέσω του
[`api-specification.md`](../api-specification.md). Δεν κάνει `import` από κώδικα άλλων υποσυστημάτων,
οπότε τρέχει και πάνω σε συστήματα άλλων ομάδων.

Σχεδιασμός: [`docs/evaluation-protocol.md`](../docs/evaluation-protocol.md) και
[`docs/evaluation-architecture.md`](../docs/evaluation-architecture.md).

## Build και tests

```bash
cd evaluation-system
mvn test       # 28 tests, πάνω σε ψεύτικους servers και στο σύστημα αναφοράς
mvn package    # φτιάχνει το target/evaluation-system.jar
```

## Εκτέλεση

**Έλεγχος συμμόρφωσης** με το spec:

```bash
java -jar target/evaluation-system.jar --cc http://localhost:8080 --elevators A=http://localhost:8081,B=http://localhost:8082
```

**Αξιολόγηση με σενάριο:**

```bash
java -jar target/evaluation-system.jar --mode evaluate --scenario scenarios/up-peak-small.csv --cc http://localhost:8080 --elevators A=http://localhost:8081
```

Όλες οι επιλογές τυπώνονται αν τρέξει χωρίς ορίσματα.

**Ελαστική λειτουργία (`--lenient`).** Κανονικά το σενάριο σταματά αν ο CC δεν έχει `GET /central/status`
και `PUT /central/config`, γιατί τα ορίζει το spec. Με `--lenient` ό,τι λείπει από αυτά (και το `/metrics`)
γίνεται **προειδοποίηση** και το σενάριο τρέχει με όσα υπάρχουν: `POST /central/requests` για τους επιβάτες
και `GET /elevators/{id}/status` για να βλέπουμε πότε μπαίνουν και πότε φτάνουν. Οι προειδοποιήσεις
τυπώνονται κάτω από τα αποτελέσματα, ώστε να φαίνεται τι **δεν** ελέγχθηκε.

## Δοκιμή στο σύστημα της ομάδας (μία εντολή)

Το `run-team-demo.sh` ξεκινά τον CC και 2 ανελκυστήρες από τα jar της ομάδας, τρέχει τον έλεγχο
συμμόρφωσης, μετά το σενάριο `team-demo.csv` με `--lenient`, και στο τέλος τα κλείνει όλα.

```bash
git worktree add --detach ~/se-main origin/main      # αντίγραφο του main δίπλα στο repo
(cd ~/se-main && mvn -q -DskipTests package)          # τα 3 jar της ομάδας
mvn -q package                                        # το jar του TS (μέσα στο evaluation-system/)
./run-team-demo.sh ~/se-main/target
```

Τα μηνύματα των προγραμμάτων της ομάδας γράφονται στο `target/demo-logs/`.
Τα id των ανελκυστήρων δίνονται με **πεζά** (`a=…,b=…`), όπως τα χρησιμοποιεί ο κώδικας της ομάδας.

## Δοκιμή χωρίς τα πραγματικά υποσυστήματα: σύστημα αναφοράς

Το `ReferenceSystem` είναι ένας απλός CC με προσομοιωμένους ανελκυστήρες που ακολουθεί **ακριβώς** το spec.
Δεν αντικαθιστά τον CC της ομάδας. Χρησιμεύει για δύο πράγματα:
1. να δοκιμάζεται ολόκληρο το TS πριν είναι έτοιμα τα πραγματικά υποσυστήματα,
2. ως **baseline**: ο αλγόριθμός του είναι σκόπιμα απλός, για σύγκριση με τον αλγόριθμο της ομάδας.

Σε ένα τερματικό:

```bash
java -cp target/evaluation-system.jar evaluation.reference.ReferenceSystem --port 8090 --floor-ms 1000 --door-ms 2000
```

Σε άλλο τερματικό (όλοι οι ανελκυστήρες εξυπηρετούνται από το ίδιο port):

```bash
java -jar target/evaluation-system.jar --mode evaluate --scenario scenarios/up-peak.csv --cc http://127.0.0.1:8090 --elevators A=http://127.0.0.1:8090,B=http://127.0.0.1:8090,C=http://127.0.0.1:8090,D=http://127.0.0.1:8090
```

## Σενάρια (`scenarios/`)

| Αρχείο | Τι δοκιμάζει |
|---|---|
| `up-peak.csv` | Πρωινή αιχμή: 30 επιβάτες σε 60 s, κυρίως από το ισόγειο |
| `down-peak.csv` | Απογευματινή αιχμή: 30 επιβάτες προς το ισόγειο |
| `inter-floor.csv` | Μεσημέρι: 30 τυχαίες διαδρομές μεταξύ ορόφων |
| `stress.csv` | Φόρτος: 40 επιβάτες μέσα σε 5 s |
| `edge-cases.csv` | Ακραίοι όροφοι, ίδιος όροφος, υπόγεια, και 2 μη έγκυρα αιτήματα που πρέπει να απορριφθούν |
| `up-peak-small.csv` | Μικρό σενάριο 8 επιβατών για γρήγορη δοκιμή |
| `team-demo.csv` | 6 επιβάτες, 2 ανελκυστήρες, 10 όροφοι: στα μέτρα του συστήματος της ομάδας |

Τα τέσσερα πρώτα φτιάχνονται από τον `ScenarioGenerator` με seed 42, οπότε κάθε φορά βγαίνουν **ακριβώς ίδια**:

```bash
java -cp target/evaluation-system.jar evaluation.scenario.ScenarioGenerator scenarios 42
```

## Δομή

| Package | Περιεχόμενο |
|---|---|
| `evaluation` | `EvaluationMain`: σημείο εκκίνησης |
| `config` | `RunConfig`, `Mode`: ορίσματα γραμμής εντολών |
| `api` | Records ένα προς ένα με τα JSON του spec, και `ApiResult` (κωδικός HTTP, σώμα, χρόνος) |
| `client` | `HttpJson` (η μόνη κλάση που ξέρει HTTP/JSON), `CentralApi`, `ElevatorApi` |
| `conformance` | Έλεγχοι C1–C7 (CC) και E1–E3 (κάθε ανελκυστήρας), `ConformanceSuite` |
| `scenario` | `Passenger`, `Scenario`, `ScenarioReader` (CSV), `ScenarioGenerator` (σενάρια με seed) |
| `reference` | `ReferenceSystem`, `SimElevator`: σύστημα αναφοράς / baseline |
| `run` | `ScenarioRunner`, `ElevatorPoller` (polling σε δικό του thread), `TripTracker`, `Trip`, `Snapshot` |
| `metrics` | `MetricsCalculator`, `RunMetrics` |
| `report` | `Report`: εκτύπωση αποτελεσμάτων |

Στα tests, οι `fake/FakeCentral` και `fake/FakeElevator` είναι ψεύτικοι servers. Με αυτούς το TS
δοκιμάζεται χωρίς να περιμένουμε τα πραγματικά υποσυστήματα.

## Μορφή σεναρίου (CSV)

```
# name: up-peak
# elevators: 4
# floors: 20
# time_s, source, destination
0, 0, 12
2, 0, 5
```

## Ιστορικό αλλαγών

### [2026-11-23] Πρώτη υλοποίηση (σκελετός)
- **Τι:** ξεχωριστό Maven module με τις κλάσεις του σχεδιασμού, 10 ελέγχους συμμόρφωσης, εκτέλεση σεναρίου,
  υπολογισμό μετρικών και 16 tests πάνω σε ψεύτικους servers.
- **Γιατί ξεχωριστό module:** το `mvn test` του κυρίως project αποτυγχάνει όσο το `TestElevator.java`
  δεν μεταγλωττίζεται. Με δικό του `pom.xml`, το TS χτίζεται και δοκιμάζεται ανεξάρτητα και
  δεν αγγίζει κανένα αρχείο άλλης ομάδας.
- **Πρώτο εύρημα:** πάνω στον πραγματικό ανελκυστήρα, οι έλεγχοι E1–E3 δίνουν 404 στο `/elevators/A`,
  γιατί ο `ElevatorServer` χρησιμοποιεί πεζό id (`/elevators/a`), ενώ το spec ορίζει κεφαλαία.
- **Επίδραση στους άλλους:** καμία. Δεν άλλαξε κανένα αρχείο εκτός του φακέλου `evaluation-system/` και των `docs/evaluation-*`.

### [2026-11-23] Σύστημα αναφοράς, γεννήτορας και σενάρια
- **Τι:** `ScenarioGenerator` (up-peak, down-peak, inter-floor με seed), 6 αρχεία σεναρίων,
  `ReferenceSystem` (CC + ανελκυστήρες που ακολουθούν το spec) και 6 νέα tests (σύνολο 22).
- **Γιατί:** κανένα πραγματικό υποσύστημα δεν υλοποιεί ακόμα όλο το spec, οπότε το σενάριο δεν
  μπορούσε να τρέξει από άκρη σε άκρη. Τώρα τρέχει, και το σύστημα αναφοράς γίνεται το baseline για σύγκριση.
- **Επίδραση στους άλλους:** καμία, όλα είναι μέσα στο `evaluation-system/`.

### [2026-11-25] Καθαρό μήνυμα όταν το σενάριο δεν μπορεί να ξεκινήσει
- **Τι:** αντί για stack trace, το TS εξηγεί αν ο CC δεν τρέχει ή αν του λείπει το `/status`. 2 νέα tests (σύνολο 24).

### [2026-11-30] Σενάριο πάνω στο σύστημα της ομάδας
- **Τι:** επιλογή `--lenient`, σενάριο `team-demo.csv`, script `run-team-demo.sh` και 4 νέα tests (σύνολο 28).
- **Γιατί:** ο αρχηγός ζήτησε να τρέχει ένα σενάριο και να ελέγχονται τα REST της ομάδας. Ο CC της ομάδας
  δεν έχει ακόμα `/status`, `/config`, `/metrics`, οπότε το αυστηρό σενάριο σταματούσε στο πρώτο βήμα.
  Με `--lenient` τρέχει με όσα υπάρχουν και λέει καθαρά τι παραλείφθηκε. Χωρίς `--lenient` το TS μένει αυστηρό.
- **Διόρθωση C3:** από τις 26/11 ο CC απαντά 400 σε κάθε άγνωστη διεύθυνση. Έτσι το C3 («0 ανελκυστήρες → 400»)
  περνούσε χωρίς να υπάρχει καν το `/config` (ψευδώς θετικό). Τώρα κρίνεται μόνο αν το `/config` δέχεται
  πρώτα μια σωστή ρύθμιση· αλλιώς γράφει «δεν κρίνεται».
- **Εύρημα:** ο CC δέχεται όροφο 999 (C5) και τον στέλνει σε ανελκυστήρα, που ξεκινά να ανεβαίνει.
- **Εύρημα 2:** στην πρώτη εκτέλεση ο a πήρε 4 επιβάτες και ο b 2, αντί για 3–3 (round-robin). Από το log του CC:
  ο έλεγχος υγείας διέγραψε τον b αλλά παρέλειψε τον a στον ίδιο γύρο (αφαίρεση από τη λίστα ενώ τη διατρέχει),
  και η νέα δήλωση πρόσθεσε τον a δεύτερη φορά, γιατί το `registerElevator` δεν ελέγχει για διπλότυπα.
  Το script πλέον διαγράφει ρητά τους ανελκυστήρες πριν τους ξαναξεκινήσει.
- **Επίδραση στους άλλους:** καμία, όλα είναι μέσα στο `evaluation-system/`.

## Τι απομένει
- Αναφορά σε αρχείο `.csv` και επαναλήψεις σεναρίου (μέσος όρος 3 εκτελέσεων)
- Endpoint στο TS για γεγονότα από τους ανελκυστήρες (απαίτηση του μαθήματος)
- Αυστηρό σενάριο πάνω στον CC της ομάδας, μόλις αποκτήσει `/status`, `/config`, `/metrics`
