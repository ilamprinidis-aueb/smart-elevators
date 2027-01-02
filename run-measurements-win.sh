#!/usr/bin/env bash
# Μετρήσεις για την τεχνική αναφορά: κάθε σενάριο τρέχει 3 φορές στο σύστημα της ομάδας ΚΑΙ στο σύστημα αναφοράς
# (baseline). Τα δύο τρέχουν ταυτόχρονα σε διαφορετικά ports, ώστε να τελειώνουμε στον μισό χρόνο. Σύνολο: περίπου 80 λεπτά.
#
# Χρήση (από τη ρίζα του project, αφού έχει γίνει mvn package):
#   ./run-measurements-win.sh                      3 εκτελέσεις, 4 σενάρια
#   ./run-measurements-win.sh 1 up-peak stress     1 εκτέλεση, μόνο αυτά τα σενάρια
#
# Αποτελέσματα: results/<ημερομηνία-ώρα>/  team.csv, baseline.csv (μία γραμμή ανά εκτέλεση), summary.csv (μέσοι όροι)

set -u

RUNS="${1:-3}"
[ $# -gt 0 ] && shift
[ $# -eq 0 ] && set -- up-peak down-peak inter-floor stress

TS_JAR="target/evaluation-system.jar"
BASE_PORT=8090
TIMEOUT=900
POLL=500

# Ίδιοι χρόνοι με τον ανελκυστήρα της ομάδας, για δίκαιη σύγκριση: μετρήσαμε 1,50 s ανά όροφο (main 6656ba5, 29/12) και
# στάση 8 s (άνοιγμα 2 + ανοιχτές 4 + κλείσιμο 2). Το baseline κινείται σε βήματα του FLOOR_MS, οπότε με 7000 ms η στάση
# του κρατά 7,5 s. Αν αλλάξει η κίνηση στο Elevator ή στο Motor, οι χρόνοι πρέπει να μετρηθούν ξανά.
SPEED=2
CAPACITY=8   # άτομα ανά ανελκυστήρα
FLOOR_MS=1500
DOOR_MS=7000

for jar in target/central-control.jar target/elevator.jar "$TS_JAR"; do
    [ -f "$jar" ] || { echo "Δεν βρέθηκε το $jar. Έτρεξε mvn package;"; exit 2; }
done
for s in "$@"; do
    [ -f "scenarios/$s.csv" ] || { echo "Δεν βρέθηκε το scenarios/$s.csv"; exit 2; }
done
for port in 8080 8081 8082 8083 8084 "$BASE_PORT"; do
    if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
        echo "Το port $port είναι ήδη πιασμένο. Κλείσε πρώτα ό,τι τρέχει εκεί."
        exit 2
    fi
done

OUT="results/$(date +%Y-%m-%d-%H%M%S)"
LOGS="$OUT/logs"
mkdir -p "$LOGS"
{
    echo "commit: $(git rev-parse --short HEAD)$(git diff --quiet HEAD -- src pom.xml || echo ' + αλλαγές χωρίς commit')"
    echo "εκτελέσεις: $RUNS, σενάρια: $*, polling: $POLL ms, όριο: $TIMEOUT s"
    echo "ομάδα: ταχύτητα $SPEED m/s, χωρητικότητα $CAPACITY · baseline: --floor-ms $FLOOR_MS --door-ms $DOOR_MS"
} | tee "$OUT/info.txt"

PIDS=()
stop_all() {
    for pid in ${PIDS[@]+"${PIDS[@]}"}; do
        # Windows (Git Bash): το kill δεν κλείνει πάντα τη Java, γι' αυτό καλούμε και το taskkill
        if [ -r "/proc/$pid/winpid" ]; then
            MSYS_NO_PATHCONV=1 taskkill /F /T /PID "$(cat "/proc/$pid/winpid")" >/dev/null 2>&1
        fi
        kill "$pid" 2>/dev/null
        wait "$pid" 2>/dev/null
    done
    PIDS=()
}
trap stop_all EXIT
trap 'echo; echo "Διακοπή. Όσα ολοκληρώθηκαν είναι στο $OUT"; exit 130' INT TERM

# Ο Mac και η οθόνη δεν πέφτουν σε ύπνο όσο τρέχει το script (με ανοιχτό καπάκι). Με σβηστή οθόνη τα προγράμματα
# μπορεί να τρέχουν πιο αργά και να αλλοιώνονται οι χρόνοι.
command -v caffeinate >/dev/null && caffeinate -di -w $$ &
command -v pmset >/dev/null && pmset -g batt | grep -q "Battery Power" && echo "Προσοχή: ο Mac τρέχει με μπαταρία. Βάλε τον στην πρίζα."

# wait_for <τι περιμένουμε> <εντολή...>: δοκιμάζει έως 15 s
wait_for() {
    local what="$1"; shift
    for _ in $(seq 75); do
        "$@" >/dev/null 2>&1 && return 0
        sleep 0.2
    done
    echo "Δεν ξεκίνησε: $what (δες $LOGS)"
    exit 1
}

# elevator_list <πλήθος> <port του A> <βήμα>: A=http://localhost:8081,B=... (βήμα 0: όλοι στο ίδιο port)
elevator_list() {
    local list="" i
    for ((i = 0; i < $1; i++)); do
        list="$list,$(id_of "$i")=http://localhost:$(($2 + i * $3))"
    done
    echo "${list#,}"
}
id_of() { printf "\\$(printf %03o $((65 + $1)))"; }

evaluate() { # <csv της εκτέλεσης> <log> <επιλογές του TS...>
    local csv="$1" log="$2"; shift 2
    exec java -jar "$TS_JAR" --mode evaluate --timeout "$TIMEOUT" --poll "$POLL" --csv "$csv" "$@" >"$log" 2>&1
}

# collect <csv εκτέλεσης> <συγκεντρωτικό csv> <αριθμός εκτέλεσης>: το --csv του TS γράφει ένα αρχείο ανά κλήση (επικεφαλίδα,
# γραμμή της εκτέλεσης, mean/stddev/min/max). Κρατάμε την επικεφαλίδα μία φορά και μόνο τη γραμμή της εκτέλεσης.
# Δεν χρησιμοποιούμε το --repeat, γιατί εκεί οι ανελκυστήρες δεν γυρίζουν στο ισόγειο ανάμεσα στις εκτελέσεις.
collect() {
    [ -s "$1" ] || return 1
    [ -f "$2" ] || head -n 1 "$1" >"$2"
    awk -F, -v OFS=, -v run="$3" 'NR == 2 { $2 = run; print }' "$1" >>"$2"
}

FAILED=0
for ((run = 1; run <= RUNS; run++)); do
    for s in "$@"; do
        n=$(sed -n 's/^# elevators: *\([0-9]*\).*/\1/p' "scenarios/$s.csv")
        log="$LOGS/$s-$run"
        echo
        echo "== $(date +%H:%M) · εκτέλεση $run/$RUNS · $s"

        # Όλα ξεκινούν από την αρχή, ώστε κάθε εκτέλεση να έχει τους ανελκυστήρες στο ισόγειο.
        java -jar target/central-control.jar >"$log-cc.log" 2>&1 &
        PIDS+=($!)
        wait_for "ο CC" grep -q "Deployed" "$log-cc.log"
        for ((i = 0; i < n; i++)); do   # ένας-ένας, για να είναι πάντα ίδια η σειρά στη λίστα του CC
            id=$(id_of "$i")
            java -jar target/elevator.jar 3 3 3 "$SPEED" "$id" "$CAPACITY" >"$log-elevator-$id.log" 2>&1 &
            PIDS+=($!)
            wait_for "ο ανελκυστήρας $id" grep -q "^201" "$log-elevator-$id.log"
        done
        java -cp "$TS_JAR" evaluation.reference.ReferenceSystem --port "$BASE_PORT" \
            --floor-ms "$FLOOR_MS" --door-ms "$DOOR_MS" >"$log-baseline.log" 2>&1 &
        PIDS+=($!)
        wait_for "το baseline" curl -sf "http://localhost:$BASE_PORT/api/v1/central/status"

        evaluate "$log-team.csv" "$log-ts-team.txt" --lenient --scenario "scenarios/$s.csv" \
            --cc http://localhost:8080 --elevators "$(elevator_list "$n" 8081 1)" &
        team=$!
        PIDS+=("$team")
        evaluate "$log-baseline.csv" "$log-ts-baseline.txt" --scenario "scenarios/$s.csv" \
            --cc "http://localhost:$BASE_PORT" --elevators "$(elevator_list "$n" "$BASE_PORT" 0)" &
        base=$!
        PIDS+=("$base")
        wait "$team" && collect "$log-team.csv" "$OUT/team.csv" "$run" || { echo "   ομάδα: ΑΠΕΤΥΧΕ, δες $log-ts-team.txt"; FAILED=1; }
        wait "$base" && collect "$log-baseline.csv" "$OUT/baseline.csv" "$run" || { echo "   baseline: ΑΠΕΤΥΧΕ, δες $log-ts-baseline.txt"; FAILED=1; }
        for who in team baseline; do
            printf '   %-9s%s\n' "$who" "$(grep -E 'δεν εξυπηρετήθηκαν|μέση αναμονή' "$log-ts-$who.txt" | tr -s ' ' | tr '\n' ' ')"
        done
        stop_all
    done
done

# Μέσοι όροι ανά σενάριο. Ο χρόνος αφορά μόνο όσους εξυπηρετήθηκαν, γι' αυτό τα unserved μένουν δίπλα.
summarize() { # <σύστημα> <csv>
    [ -f "$2" ] || return
    awk -F, -v who="$1" 'NR > 1 {
        if (!($1 in n)) order[++k] = $1
        n[$1]++; rej[$1] += $4; uns[$1] += $5; w[$1] += $6; mx[$1] += $7; j[$1] += $8
        if (n[$1] == 1 || $8 < lo[$1]) lo[$1] = $8
        if (n[$1] == 1 || $8 > hi[$1]) hi[$1] = $8
    } END {
        for (i = 1; i <= k; i++) { s = order[i]
            printf "%s,%s,%d,%.1f,%.1f,%.1f,%.1f,%.1f,%.1f,%.1f\n", s, who, n[s], rej[s]/n[s], uns[s]/n[s],
                w[s]/n[s], mx[s]/n[s], j[s]/n[s], lo[s], hi[s] }
    }' "$2"
}
export LC_ALL=C   # δεκαδικά με τελεία
{
    echo "scenario,system,runs,avgRejected,avgUnserved,avgWaitS,avgMaxWaitS,avgJourneyS,minAvgJourneyS,maxAvgJourneyS"
    { summarize team "$OUT/team.csv"; summarize baseline "$OUT/baseline.csv"; } | sort -t, -k1,1 -s
} >"$OUT/summary.csv"

echo
echo "== Μέσοι όροι ($OUT/summary.csv)"
column -s, -t "$OUT/summary.csv"
exit "$FAILED"
