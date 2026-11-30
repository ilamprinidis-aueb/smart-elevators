# Πρότυπο Διεπαφών REST — Ομάδα MAVENGERS

> *Βασίστηκε στο πρότυπο της ομάδας JAVENGERS.*

## 1. Συντομογραφίες Υποσυστημάτων & Συμβάσεις

Σε αυτό το έγγραφο χρησιμοποιούνται οι εξής συντομογραφίες για τα 4 υποσυστήματα:
* **CC (Central Controller):** Κεντρικό σύστημα ελέγχου
* **EC (Elevator Controller):** Σύστημα ελέγχου ανελκυστήρα
* **UI (User Interface):** Διεπαφή χρήστη 
* **TS (Testing / Evaluation System):** Σύστημα δοκιμών και αξιολόγησης

### Γενικές Συμβάσεις Δεδομένων
* **Μορφή ανταλλαγής δεδομένων:** `application/json; charset=UTF-8`
* **Αναγνωριστικό Ανελκυστήρα (`id` / `elevatorId`):** `String` (π.χ. `"A"`, `"B"`, ..., `"T"`)
* **Αρίθμηση Ορόφων (`floor`):** `int` (`0` για το ισόγειο, `1..199` για ορόφους, αρνητικοί αριθμοί για υπόγεια)

---

## 2. Κεντρικό Σύστημα Ελέγχου (CC)

### 2.1. Υποβολή Αιτήματος Μετακίνησης
`POST /api/v1/central/requests`

* **Τι κάνει:** Δέχεται τα αιτήματα μετακίνησης επιβατών (*«θέλω να πάω από τον Χ όροφο στον Υ»*), εκτελεί τον αλγόριθμο ανάθεσης και επιστρέφει τον ανελκυστήρα που επιλέχθηκε.
* **Ποιος το στέλνει:** `UI`, `TS`
* **Τι δέχεται (Request Body):**
  * `sourceFloor` (`int`): Όροφος επιβίβασης
  * `destinationFloor` (`int`): Όροφος προορισμού
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK` (Επιτυχής ανάθεση) ή `400 Bad Request` (Μη έγκυρος όροφος)
  * `status` (`int`): `200` ή `400`
  * `assignedElevator` (`String`): Το γράμμα του ανελκυστήρα που ανατέθηκε

#### Παράδειγμα Request JSON
```json
{
  "sourceFloor": 0,
  "destinationFloor": 5
}
```

#### Παράδειγμα Response JSON
```json
{
  "status": 200,
  "assignedElevator": "B"
}
```

---

### 2.2. Παραμετροποίηση Συστήματος & Reset Μετρικών
`PUT /api/v1/central/config`

* **Τι κάνει:** Δέχεται ένα νέο configuration για να εκτελεστεί το σύστημα. Χρησιμοποιείται κυρίως για να τρέξουν πολλαπλά σενάρια δοκιμών (tests) στο ίδιο πρόγραμμα και κάνει **reset** τα metrics που κρατάει το σύστημα.
* **Ποιος το στέλνει:** `TS`
* **Τι δέχεται (Request Body):**
  * `totalElevators` (`int`): Συνολικός αριθμός ανελκυστήρων 
  * `totalFloors` (`int`): Συνολικός αριθμός ορόφων 
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK` ή `400 Bad Request`
  * `status` (`int`): `200` ή `400`

#### Παράδειγμα Request JSON
```json
{
  "totalElevators": 4,
  "totalFloors": 20
}
```

#### Παράδειγμα Response JSON
```json
{
  "status": 200
}
```

---

### 2.3. Κατάσταση Κεντρικού Συστήματος
`GET /api/v1/central/status`

* **Τι κάνει:** Το κεντρικό σύστημα επιστρέφει τη συνολική κατάσταση λειτουργίας στην οποία βρίσκεται.
* **Ποιος το στέλνει:** `EC`, `UI`, `TS`
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK`
  * `status` (`String`): `"OPERATIONAL"` | `"EMERGENCY_STOP"` | `"NO_POWER"`
  * `timestamp` (`int`): Αριθμός δευτερολέπτων από την εκκίνηση του συστήματος ή από την τελευταία κλήση του config.

#### Παράδειγμα Response JSON
```json
{
  "status": "OPERATIONAL",
  "timestamp": 145
}
```

---

### 2.4. Λήψη Μετρικών Απόδοσης (Metrics)
`GET /api/v1/central/metrics`

* **Τι κάνει:** Επιστρέφει τα metrics απόδοσης που έχει υπολογίσει το Κεντρικό Σύστημα (`CC`).
* **Ποιος το στέλνει:** `TS`
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK`
  * `averageWaitTimeSeconds` (`int`): Μέσος χρόνος αναμονής σε δευτερόλεπτα
  * `averageJourneyTimeSeconds` (`int`): Μέσος χρόνος ταξιδιού σε δευτερόλεπτα
  * `maxWaitTimeSeconds` (`int`): Μέγιστος χρόνος αναμονής σε δευτερόλεπτα
  * `overloadedRejections` (`int`): Αριθμός απορρίψεων λόγω υπερφόρτωσης

#### Παράδειγμα Response JSON
```json
{
  "averageWaitTimeSeconds": 12,
  "averageJourneyTimeSeconds": 38,
  "maxWaitTimeSeconds": 45,
  "overloadedRejections": 2
}
```
---
### 2.5. Εντολή Προσθήκης ανελκυστήρα
`POST /api/v1/central/{id}/stops`

* **Τι κάνει:** Το κεντρικό σύστημα μαθαίνει για την λειτουργία (παύση λειτουργίας) ενός ανελκυστήρα.
* **Ποιος το στέλνει:** `EC`, `TS`
* **Τι δέχεται (Request Body):**
  * `sourceFloor` (`int`): Ο όροφος-στόχος στον οποίο πρέπει να πάει ο ανελκυστήρας
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK` ή `400 Bad Request`
  * `destinationFloor` (`int`): `200` ή `400`

#### Παράδειγμα Request JSON
```json
{
  "sourceFloor": 0,
  "destinationFloor": 5
}
```

#### Παράδειγμα Response JSON
```json
{
  "status": 200
}
```

---

## 3. Σύστημα Ελέγχου Ανελκυστήρα (EC)

### 3.1. Εντολή Προσθήκης Στάσης
`POST /api/v1/elevators/{id}/stops`

* **Τι κάνει:** Ο ανελκυστήρας `{id}` δέχεται εντολή να μεταβεί σε έναν συγκεκριμένο όροφο.
* **Ποιος το στέλνει:** `CC`, `TS`
* **Τι δέχεται (Request Body):**
  * `sourceFloor` (`int`): Ο όροφος-στόχος στον οποίο πρέπει να πάει ο ανελκυστήρας
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK` ή `400 Bad Request`
  * `destinationFloor` (`int`): `200` ή `400`

#### Παράδειγμα Request JSON
```json
{
  "sourceFloor": 0,
  "destinationFloor": 5
}
```

#### Παράδειγμα Response JSON
```json
{
  "status": 200
}
```

---

### 3.2. Εμφάνιση Μηνύματος στην Οθόνη Ανελκυστήρα
`POST /api/v1/elevators/{id}/message`

* **Τι κάνει:** Δείχνει ένα μήνυμα στην οθόνη του ανελκυστήρα `{id}` (για περιπτώσεις έκτακτης ανάγκης ή ό,τι άλλο ενδέχεται να προσθέσουμε). Αν σταλεί μήνυμα με περιεχόμενο `null`, θεωρείται πως ο ανελκυστήρας επιστρέφει/συνεχίζει στη φυσιολογική του κατάσταση.
* **Ποιος το στέλνει:** `CC`
* **Τι δέχεται (Request Body):**
  * `message` (`String` ή `null`): Το κείμενο του μηνύματος προς εμφάνιση
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK` ή `400 Bad Request`
  * `status` (`int`): `200` ή `400`

#### Παράδειγμα Request JSON (Έκτακτο Μήνυμα)
```json
{
  "message": "ΠΡΟΣΟΧΗ: Εκκένωση ανελκυστήρα."
}
```

#### Παράδειγμα Request JSON (Επαναφορά σε φυσιολογική κατάσταση)
```json
{
  "message": null
}
```

#### Παράδειγμα Response JSON
```json
{
  "status": 200
}
```

---

### 3.3. Ανάκτηση Κατάστασης Ανελκυστήρα
`GET /api/v1/elevators/{id}/status`

* **Τι κάνει:** Επιστρέφει την πλήρη τρέχουσα κατάσταση (status) του ανελκυστήρα `{id}`.
* **Ποιος το στέλνει:** `CC`, `TS`
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK`
  * `elevatorId` (`String`): Το αναγνωριστικό γράμμα του ανελκυστήρα (π.χ. `"B"`)
  * `operatingState` (`String`): `"NORMAL"` | `"EMERGENCY_STOP"` | `"FIRE_ALARM"` | `"OVERLOADED"`
  * `currentFloor` (`int`): Τρέχων όροφος
  * `direction` (`String`): `"UP"` | `"DOWN"` | `"IDLE"`
  * `doorState` (`String`): `"CLOSE"` | `"OPEN"` | `"CLOSING"` | `"OPENING"`
  * `currentWeightKg` (`float`): Τρέχον βάρος σε κιλά
  * `nextStops` (`int[]`): Πίνακας ακεραίων με τις επόμενες προγραμματισμένες στάσεις

#### Παράδειγμα Response JSON
```json
{
  "elevatorId": "B",
  "operatingState": "NORMAL",
  "currentFloor": 3,
  "direction": "UP",
  "doorState": "CLOSE",
  "currentWeightKg": 320.5,
  "nextStops": [5, 8]
}
```

---

## 4. Διεπαφή Χρήστη (UI)

### 4.1. Εμφάνιση Μηνύματος στην Οθόνη Ορόφου
`POST /api/v1/ui/{floor}/message`


* **Τι κάνει:** Δείχνει ένα μήνυμα στην οθόνη του UI στον όροφο `{floor}` (για περιπτώσεις έκτακτης ανάγκης ή ό,τι άλλο χρειάζεται οποιαδήποτε ομάδα). Αν σταλεί μήνυμα με περιεχόμενο `null`, θεωρείται πως το UI επιστρέφει/συνεχίζει στη φυσιολογική του κατάσταση.
* **Ποιος το στέλνει:** `CC`
* **Τι δέχεται (Request Body):**
  * `message` (`String` ή `null`): Το κείμενο του μηνύματος προς εμφάνιση
* **Τι επιστρέφει (Response Body & HTTP Status):**
  * HTTP Status: `200 OK` ή `400 Bad Request`
  * `status` (`int`): `200` ή `400`

#### Παράδειγμα Request JSON
```json
{
  "message": "Ο ανελκυστήρας Β είναι προσωρινά εκτός λειτουργίας."
}
```

#### Παράδειγμα Response JSON
```json
{
  "status": 200
}
```