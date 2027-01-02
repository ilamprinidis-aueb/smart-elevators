#!/usr/bin/env bash
# Επίδειξη του TS πάνω στο πραγματικό σύστημα της ομάδας, με μία εντολή:
#   1. ξεκινά τον CC και 2 ανελκυστήρες (A, B) από τα jar της ομάδας,
#   2. τρέχει τον έλεγχο συμμόρφωσης (REST endpoints του spec),
#   3. τρέχει το σενάριο scenarios/team-demo.csv με --lenient,
#   4. κλείνει όλα τα προγράμματα στο τέλος (και με Ctrl+C).
#
# Χρήση (από τη ρίζα του project, αφού έχει γίνει mvn package):
#   ./run-team-demo-win.sh              τα jar της ομάδας από το target/ (το ίδιο build με το TS)
#   ./run-team-demo-win.sh <φάκελος>    τα central-control.jar και elevator.jar από άλλον φάκελο
#
# Τα μηνύματα των προγραμμάτων της ομάδας γράφονται στο target/demo-logs/, για να μη μπερδεύονται με του TS.

set -u

TEAM_JARS="${1:-target}"
TS_JAR="target/evaluation-system.jar"
LOGS="target/demo-logs"
CAPACITY=8   # άτομα ανά ανελκυστήρα (6ο όρισμα). Οι παλιότερες εκδόσεις του elevator.jar το αγνοούν.

for jar in "$TEAM_JARS/central-control.jar" "$TEAM_JARS/elevator.jar" "$TS_JAR"; do
    if [ ! -f "$jar" ]; then
        echo "Δεν βρέθηκε το $jar. Έτρεξε mvn package;"
        exit 2
    fi
done

for port in 8080 8081 8082; do
    if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
        echo "Το port $port είναι ήδη πιασμένο. Κλείσε πρώτα ό,τι τρέχει εκεί (Ctrl+C στο παράθυρό του)."
        exit 2
    fi
done

mkdir -p "$LOGS"
PIDS=()
# Windows (Git Bash): το kill δεν κλείνει πάντα τη Java, γι' αυτό καλούμε και το taskkill
stop() {
    for pid in "$@"; do
        if [ -r "/proc/$pid/winpid" ]; then
            MSYS_NO_PATHCONV=1 taskkill /F /T /PID "$(cat "/proc/$pid/winpid")" >/dev/null 2>&1
        fi
        kill "$pid" 2>/dev/null
    done
}
cleanup() {
    echo
    echo "== Κλείνω CC και ανελκυστήρες"
    stop "${PIDS[@]}"
}
trap cleanup EXIT

echo "== Ξεκινά ο CC (port 8080)"
java -jar "$TEAM_JARS/central-control.jar" >"$LOGS/cc.log" 2>&1 &
PIDS+=($!)
sleep 2   # ο CC πρέπει να ακούει πριν ξεκινήσουν οι ανελκυστήρες, γιατί αυτοί δηλώνονται σε αυτόν

echo "== Ξεκινούν οι ανελκυστήρες A (8081) και B (8082)"
java -jar "$TEAM_JARS/elevator.jar" 3 3 3 2 A "$CAPACITY" >"$LOGS/elevator-a.log" 2>&1 &
PIDS+=($!)
java -jar "$TEAM_JARS/elevator.jar" 3 3 3 2 B "$CAPACITY" >"$LOGS/elevator-b.log" 2>&1 &
PIDS+=($!)
sleep 3

ELEVATORS="A=http://localhost:8081,B=http://localhost:8082"

echo
echo "== 1/2 Έλεγχος συμμόρφωσης"
java -jar "$TS_JAR" --cc http://localhost:8080 --elevators "$ELEVATORS"

# Ο έλεγχος C5 στέλνει επίτηδες όροφο 999. Αν ο CC τον δεχτεί, ένας ανελκυστήρας ξεκινά για τον 999
# και θα χαλούσε το σενάριο. Γι' αυτό ξαναξεκινάμε τους ανελκυστήρες από το ισόγειο.
echo
echo "== Επανεκκίνηση ανελκυστήρων, για να ξεκινήσει το σενάριο από καθαρή κατάσταση"
stop "${PIDS[1]}" "${PIDS[2]}"
sleep 1
# Πριν τους ξαναξεκινήσουμε, ο CC πρέπει να τους έχει βγάλει από τη λίστα του. Αλλιώς η νέα δήλωση τους γράφει
# δεύτερη φορά: π.χ. [A, A, B] και ο A παίρνει 2/3 των επιβατών. Το DELETE (endpoint της ομάδας, εκτός spec) στο main
# b2755e4 (8/12) απαντά 200 χωρίς να διαγράφει. Γι' αυτό περιμένουμε και τον έλεγχο υγείας του CC, που τρέχει κάθε 2,5 s
# και μπορεί να βγάζει έναν ανελκυστήρα τη φορά (2 γύροι = 5 s, και λίγο περιθώριο).
for id in A B; do
    curl -s -o /dev/null -X DELETE "http://localhost:8080/api/v1/central/elevators/$id"
done
sleep 8
java -jar "$TEAM_JARS/elevator.jar" 3 3 3 2 A "$CAPACITY" >>"$LOGS/elevator-a.log" 2>&1 &
PIDS+=($!)
java -jar "$TEAM_JARS/elevator.jar" 3 3 3 2 B "$CAPACITY" >>"$LOGS/elevator-b.log" 2>&1 &
PIDS+=($!)
sleep 3

echo
echo "== 2/2 Σενάριο team-demo (6 επιβάτες, περίπου 1–2 λεπτά)"
java -jar "$TS_JAR" --mode evaluate --lenient --timeout 240 --poll 500 \
    --scenario scenarios/team-demo.csv --cc http://localhost:8080 --elevators "$ELEVATORS"
