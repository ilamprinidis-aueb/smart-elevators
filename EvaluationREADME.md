# Σύστημα Δοκιμών & Αξιολόγησης (TS)

Ανεξάρτητο πρόγραμμα (`evaluation-system.jar`, package `evaluation`). Δοκιμάζει το σύστημα ανελκυστήρων **μόνο μέσω REST**, όπως ορίζει το [`api-specification.md`](api-specification.md). Δεν κάνει `import` από άλλα υποσυστήματα, άρα τρέχει και σε συστήματα άλλων ομάδων.

Σχεδιασμός: [`docs/evaluation-protocol.md`](docs/evaluation-protocol.md), [`docs/evaluation-architecture.md`](docs/evaluation-architecture.md), [`docs/evaluation-system-design.md`](docs/evaluation-system-design.md).

## Build

```bash
mvn test       # όλα τα tests (του TS: src/test/java/evaluation) και κάλυψη: target/site/jacoco/index.html
mvn package    # target/evaluation-system.jar, μαζί με τα jar των άλλων
mvn compile checkstyle:checkstyle spotbugs:spotbugs   # αναφορές στο target/reports/
```

## Εκτέλεση

```bash
# Έλεγχος συμμόρφωσης με το spec (C1–C7 για τον CC, E1–E3 για κάθε ανελκυστήρα)
java -jar target/evaluation-system.jar --cc http://localhost:8080 --elevators A=http://localhost:8081,B=http://localhost:8082

# Αξιολόγηση με σενάριο
java -jar target/evaluation-system.jar --mode evaluate --scenario scenarios/up-peak-small.csv --cc http://localhost:8080 --elevators A=http://localhost:8081
```

| Επιλογή | Τι κάνει | Προεπιλογή |
|---|---|---|
| `--cc <url>` | Διεύθυνση του CC (υποχρεωτική) | |
| `--elevators A=<url>,B=…` | Διευθύνσεις ανελκυστήρων, id με κεφαλαία όπως στο spec | |
| `--mode conformance\|evaluate` | Έλεγχος συμμόρφωσης ή σενάριο | `conformance` |
| `--scenario <csv>` | Σενάριο (υποχρεωτικό για `evaluate`) | |
| `--timeout <s>` | Μέγιστη διάρκεια σεναρίου | 600 |
| `--poll <ms>` | Κάθε πόσο ρωτάμε τους ανελκυστήρες. Το `0` σημαίνει καθόλου (θέλει `--listen`) | 1000 |
| `--listen <port>` | Δέχεται γεγονότα στο `POST /api/v1/evaluation/events` | ανενεργό |
| `--lenient` | Τρέχει και σε CC χωρίς `/status`, `/config`, `/metrics`. Ό,τι λείπει γίνεται προειδοποίηση | ανενεργό |
| `--repeat <N>` | Τρέχει το σενάριο N φορές και τυπώνει μέσο όρο, ± (τυπική απόκλιση), min και max κάθε μετρικής | 1 |
| `--csv <αρχείο>` | Γράφει τα αποτελέσματα και σε CSV: μία γραμμή ανά εκτέλεση και από κάτω `mean`, `stddev`, `min`, `max`. Στον έλεγχο συμμόρφωσης, μία γραμμή ανά έλεγχο | |

**Προσοχή στο `--repeat`:** οι ανελκυστήρες δεν γυρίζουν στο ισόγειο ανάμεσα στις εκτελέσεις, εκτός αν το `PUT /central/config` τους μηδενίζει (όπως στο σύστημα αναφοράς). Στο σύστημα της ομάδας η 2η και η 3η εκτέλεση ξεκινούν από όπου σταμάτησε η προηγούμενη, και το TS το λέει με προειδοποίηση στην οθόνη.

```bash
java -jar target/evaluation-system.jar --mode evaluate --scenario scenarios/up-peak-small.csv --repeat 3 --csv results/up-peak-small.csv --cc http://127.0.0.1:8090 --elevators A=http://127.0.0.1:8090,B=http://127.0.0.1:8090,C=http://127.0.0.1:8090,D=http://127.0.0.1:8090
```

Το CSV έχει δεκαδικά με τελεία και UTF-8 με BOM, ώστε το Excel να δείχνει σωστά τα ελληνικά. Οι στήλες `cc_*` είναι ό,τι λέει ο ίδιος ο CC στο `/metrics` και μένουν κενές αν δεν απάντησε.

**Κωδικοί εξόδου:**

| Κωδικός | Σημασία |
|---|---|
| 0 | Όλα πέρασαν |
| 1 | Κάποιος έλεγχος απέτυχε |
| 2 | Λάθος ορίσματα |
| 3 | Το σενάριο δεν μπορεί να ξεκινήσει: λείπει ή έχει λάθος το αρχείο, ή δεν είναι έτοιμος ο CC |

## Σύστημα της ομάδας (μία εντολή)

```bash
mvn -q package && ./run-team-demo.sh            # jar από το target/
./run-team-demo.sh <φάκελος με central-control.jar και elevator.jar>   # jar άλλης ομάδας
```

Το script κάνει τα εξής:
1. Ξεκινά τον CC και 2 ανελκυστήρες.
2. Τρέχει τον έλεγχο συμμόρφωσης.
3. Τρέχει το `team-demo.csv` με `--lenient`.
4. Τα κλείνει όλα.

Τα logs γράφονται στο `target/demo-logs/`.

## Σύστημα αναφοράς (χωρίς τα πραγματικά υποσυστήματα)

Το `ReferenceSystem` είναι ένας απλός CC με προσομοιωμένους ανελκυστήρες που ακολουθεί **ακριβώς** το spec. Χρησιμεύει:
- για δοκιμή του TS από άκρη σε άκρη
- ως **baseline** για σύγκριση με τον αλγόριθμο της ομάδας

```bash
# τερματικό 1   (--ts <url>: στέλνει και γεγονότα στο TS)
java -cp target/evaluation-system.jar evaluation.reference.ReferenceSystem --port 8090 --floor-ms 1000 --door-ms 2000
# τερματικό 2   (όλοι οι ανελκυστήρες στο ίδιο port)
java -jar target/evaluation-system.jar --mode evaluate --scenario scenarios/up-peak.csv --cc http://127.0.0.1:8090 --elevators A=http://127.0.0.1:8090,B=http://127.0.0.1:8090,C=http://127.0.0.1:8090,D=http://127.0.0.1:8090
```

Μόνο με γεγονότα, χωρίς polling:
- στο τερματικό 1 πρόσθεσε `--ts http://127.0.0.1:9000`
- στο τερματικό 2 πρόσθεσε `--listen 9000 --poll 0`

## Μετρήσεις (3 εκτελέσεις ανά σενάριο)

```bash
mvn -q package && ./run-measurements.sh       # 4 σενάρια × 3
./run-measurements.sh 1 up-peak               # 1 εκτέλεση, ένα σενάριο
```

Τρέχει παράλληλα το σύστημα της ομάδας και το baseline, με ίδιους επιβάτες. Πριν από κάθε εκτέλεση τα ξεκινά όλα από την αρχή, γι' αυτό δεν χρησιμοποιεί το `--repeat`. Αποτελέσματα στο `results/<ημερομηνία-ώρα>/`: `team.csv`, `baseline.csv`, `summary.csv` (μέσοι όροι), `info.txt` (commit και ρυθμίσεις), `logs/`.

**Ακρίβεια:** polling κάθε 500 ms, άρα σφάλμα έως περίπου 0,5 s. Όροφος: 1,5 s και στα δύο (της ομάδας μετρημένο στο main `6656ba5`, 29/12). Στάση: 8 s στην ομάδα, 7,5 s στο baseline, άρα μικρό πλεονέκτημα του baseline.

## Γεγονότα από τους ανελκυστήρες: πρόταση για το spec

Δεν έχει ακόμα συμφωνηθεί με την ομάδα.

| | |
|---|---|
| **Endpoint** | `POST /api/v1/evaluation/events` |
| **Ποιος στέλνει** | EC, σε κάθε αλλαγή ορόφου, πόρτας ή κατεύθυνσης |
| **Σώμα** | Ίδιο με το `GET /api/v1/elevators/{id}/status` (§3.3). Υποχρεωτικά: `elevatorId`, `currentFloor`, `doorState` |
| **Απάντηση** | `200` ή `400`, με σώμα `{"status": …}` |
| **Διεύθυνση TS** | Όρισμα εκκίνησης του ανελκυστήρα (π.χ. `--ts http://localhost:9000`). Αν λείπει, ο ανελκυστήρας δεν στέλνει τίποτα. Αν το TS δεν απαντά, ο ανελκυστήρας συνεχίζει κανονικά |

## Σενάρια (`scenarios/`)

| Αρχείο | Τι δοκιμάζει |
|---|---|
| `up-peak.csv` | 30 επιβάτες σε 60 s, κυρίως από το ισόγειο |
| `down-peak.csv` | 30 επιβάτες προς το ισόγειο |
| `inter-floor.csv` | 30 τυχαίες διαδρομές μεταξύ ορόφων |
| `stress.csv` | 40 επιβάτες σε 5 s |
| `edge-cases.csv` | Ακραίοι όροφοι, υπόγεια, ίδιος όροφος, 2 μη έγκυρα αιτήματα |
| `up-peak-small.csv` | 8 επιβάτες, για γρήγορη δοκιμή |
| `team-demo.csv` | 6 επιβάτες, 2 ανελκυστήρες, 10 όροφοι |

Τα 4 πρώτα παράγονται πάντα ίδια (seed 42) με:

```bash
java -cp target/evaluation-system.jar evaluation.scenario.ScenarioGenerator scenarios 42
```

Μορφή αρχείου (`time_s, source, destination`):

```
# name: up-peak
# elevators: 4
# floors: 20
0, 0, 12
2, 0, 5
```

## Δομή (`src/main/java/evaluation/`)

| Package | Περιεχόμενο |
|---|---|
| `evaluation` | `EvaluationMain` (σημείο εκκίνησης) |
| `config` | `RunConfig`, `Mode` (ορίσματα) |
| `api` | Records ένα προς ένα με τα JSON του spec, `ApiResult` |
| `client` | `HttpJson` (η μόνη κλάση με HTTP/JSON), `CentralApi`, `ElevatorApi` |
| `conformance` | Έλεγχοι C1–C7, E1–E3, `ConformanceSuite` |
| `scenario` | `ScenarioReader` (CSV), `ScenarioGenerator`, `Scenario`, `Passenger` |
| `run` | `ScenarioRunner`, `ElevatorPoller`, `TripTracker`, `Trip`, `Snapshot` |
| `events` | `EventServer` (γεγονότα από τους ανελκυστήρες) |
| `metrics` | `MetricsCalculator`, `RunMetrics` |
| `report` | `Report` (εκτύπωση) |
| `reference` | `ReferenceSystem`, `SimElevator` (baseline) |

Στα tests, οι `fake/FakeCentral` και `fake/FakeElevator` είναι ψεύτικοι servers.

## Γνωστά ευρήματα στο σύστημα της ομάδας

| Εύρημα | Συνέπεια |
|---|---|
| Σε όροφο 999 ο CC απαντά 200 με `assignedElevator: null` αντί για 400 | Το C5 αποτυγχάνει |
| Ο CC δεν έχει `/status`, `/config`, `/metrics` | Οι έλεγχοι γι' αυτά αποτυγχάνουν. Το σενάριο τρέχει μόνο με `--lenient` |
| Το `/status` των ανελκυστήρων δεν έχει `currentWeightKg` και `nextStops` | Το E1 αποτυγχάνει (§3.3) |
| Οι ανελκυστήρες δέχονται μόνο ορόφους 0–20, ενώ το spec επιτρέπει υπόγεια | Το E3 αποτυγχάνει |

Διορθώθηκε στις 29/12: το `DELETE /central/elevators/{id}` διαγράφει πλέον τον ανελκυστήρα.

Αποτέλεσμα στο main `6656ba5`: συμμόρφωση **4/13**, team-demo **6/6** επιβάτες (A=3, B=3), μέση αναμονή 14,3 s. Στο `b2755e4` ήταν 6/13 και 20,6 s.

## Τι απομένει

- Συμφωνία για τα γεγονότα και αποστολή τους από τον πραγματικό ανελκυστήρα
- CI
- Αυστηρό σενάριο (χωρίς `--lenient`) μόλις ο CC αποκτήσει `/status`, `/config`, `/metrics`
- Δοκιμή σε σύστημα άλλης ομάδας ([οδηγός](docs/ts-other-team-guide.md))

## Ιστορικό αλλαγών

| Ημ/νία | Αλλαγή | Γιατί | Tests |
|---|---|---|---|
| 23/11 | Πρώτη υλοποίηση: έλεγχοι συμμόρφωσης, εκτέλεση σεναρίου, μετρικές, ψεύτικοι servers | Βασική λειτουργία του TS | 16 |
| 23/11 | Σύστημα αναφοράς, `ScenarioGenerator`, 6 σενάρια | Κανένα υποσύστημα δεν υλοποιούσε όλο το spec, οπότε χρειαζόταν baseline | 22 |
| 25/11 | Καθαρό μήνυμα αντί για stack trace όταν το σενάριο δεν ξεκινά | Ευκολότερη διάγνωση | 24 |
| 30/11 | `--lenient`, `team-demo.csv`, `run-team-demo.sh`. Διόρθωση ψευδώς θετικού στο C3 | Ο CC της ομάδας δεν έχει `/status`, `/config`, `/metrics` | 28 |
| 30/11 | `EventServer`, `--listen`, `--poll 0`, πρόταση για το spec | Το μάθημα ζητά REST **από** τους ανελκυστήρες | 34 |
| 1/12 | Το `/stops` στέλνει `{sourceFloor, destinationFloor}` | Αλλαγή του spec §3.1 | 34 |
| 2/12 | Το demo περιμένει 8 s πριν ξαναξεκινήσει τους ανελκυστήρες | Το bug του DELETE στον CC | 34 |
| 8/12 | Μεταφορά από το module `evaluation-system/` στο κοινό project: `src/…/evaluation`, 4ο jar στο κοινό `pom.xml`, Google Java Format | Απόφαση του αρχηγού: ένα `pom.xml` για όλους. Κανένα αρχείο άλλων δεν άλλαξε | 34 (58 συνολικά) |
| 19/12 | JaCoCo στο κοινό `pom.xml` (μόνο αναφορά), tests για `Report` και λάθος ορίσματα | Η κάλυψη μετρά στον βαθμό. Του TS: 81,6% → 86,9% των γραμμών | 44 (68 συνολικά) |
| 19/12 | CheckStyle και SpotBugs στο `pom.xml` (μόνο αναφορές). `AtomicInteger` στον `ElevatorPoller`, άγκιστρα σε 13 `if` | Στατική ανάλυση. Ευρήματα TS: CheckStyle 100 → 87, SpotBugs 19 → 17 | 44 (68 συνολικά) |
| 25/12 | `--repeat` και `--csv`: μέσος όρος, ±, min, max και αρχείο CSV. Κλάσεις `Summary`, `MetricColumn`, `CsvReport`. Προειδοποίηση όταν `--repeat` > 1 | Αναφορά αποτελεσμάτων σε CSV και μέσος όρος 3 εκτελέσεων | 57 (81 συνολικά) |
| 29/12 | Χωρητικότητα στο `run-team-demo.sh` | Ο νέος ανελκυστήρας δεν ξεκινά χωρίς 6ο όρισμα | 57 (81 συνολικά) |
| 29/12 | `run-measurements.sh`: ομάδα και baseline παράλληλα, 3 εκτελέσεις ανά σενάριο, μέσοι όροι | Συγκρίσιμα νούμερα για την τεχνική αναφορά | 57 (81 συνολικά) |
| 29/12 | Baseline στα 1500 ms ανά όροφο στο `run-measurements.sh` (ήταν 1800), νέα ευρήματα στο README | Ο ανελκυστήρας κινείται πλέον με πραγματικό χρόνο και κάνει 1,50 s ανά όροφο, από 1,81 s | 57 (133 συνολικά) |
| 29/12 | `EvaluationMainTest`: κωδικοί εξόδου, `--csv`, `--repeat`, `--listen`, `--lenient`. Η λογική της `main` πήγε στη `run`, που επιστρέφει τον κωδικό | Το `System.exit` έκλεινε και τα tests. Κάλυψη TS: 84,5% → 91,5% των γραμμών | 66 (142 συνολικά) |
| 29/12 | Καθαρό μήνυμα και κωδικός 3 όταν λείπει ή έχει λάθος το αρχείο σεναρίου | Έβγαινε stack trace και κωδικός 1, δηλαδή «απέτυχε έλεγχος» | 68 (144 συνολικά) |
| 30/12 | Προειδοποίηση όσο τρέχει το σενάριο, αν ένας ανελκυστήρας δεν δώσει κατάσταση 3 φορές στη σειρά. Οδηγός [`ts-other-team-guide.md`](docs/ts-other-team-guide.md) | Το TS περίμενε σιωπηλά ως το `--timeout`. Διεύθυνση χωρίς `http://` σταματούσε όλο το polling | 73 (149 συνολικά) |

Τα hash πριν τις 8/12 αναφέρονται στο ιστορικό του `main` πριν το force push. Τα αρχικά commits του TS, με τα AI trailers, βρίσκονται στο `feature/evaluation-system`.
