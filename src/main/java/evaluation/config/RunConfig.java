package evaluation.config;

import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Όλες οι ρυθμίσεις μιας εκτέλεσης, όπως δίνονται στη γραμμή εντολών. Οι διευθύνσεις δεν είναι
 * "καρφωμένες" στον κώδικα, ώστε το TS να τρέχει πάνω σε οποιοδήποτε σύστημα.
 */
public record RunConfig(
    String ccUrl,
    Map<String, String> elevatorUrls,
    Mode mode,
    Path scenarioFile,
    Duration timeout,
    long pollIntervalMs,
    boolean lenient,
    Integer listenPort,
    int repeat,
    Path csvFile) {

  public static final String USAGE =
      String.join(
          "\n",
          "Χρήση: java -jar evaluation-system.jar --cc <url> [επιλογές]",
          "  --cc <url>                 διεύθυνση του Κεντρικού Συστήματος, π.χ."
              + " http://localhost:8080",
          "  --elevators A=<url>,B=...  διευθύνσεις ανελκυστήρων",
          "  --mode conformance|evaluate (προεπιλογή: conformance)",
          "  --scenario <αρχείο.csv>    σενάριο (υποχρεωτικό για evaluate)",
          "  --timeout <δευτερόλεπτα>   μέγιστη διάρκεια σεναρίου (προεπιλογή: 600)",
          "  --poll <ms>                κάθε πόσο ρωτάμε τους ανελκυστήρες (προεπιλογή: 1000, 0 ="
              + " καθόλου)",
          "  --listen <port>            ακούμε γεγονότα από τους ανελκυστήρες στο POST"
              + " /api/v1/evaluation/events",
          "  --lenient                  σενάριο και σε CC χωρίς /status, /config, /metrics (μόνο"
              + " προειδοποιήσεις)",
          "  --repeat <N>               τρέχει το σενάριο N φορές και δίνει μέσο όρο (προεπιλογή:"
              + " 1)",
          "                             Οι ανελκυστήρες δεν γυρίζουν στο ισόγειο ανάμεσα στις"
              + " εκτελέσεις, εκτός αν το PUT /central/config τους μηδενίζει",
          "  --csv <αρχείο.csv>         γράφει τα αποτελέσματα και σε αρχείο CSV");

  /**
   * Διαβάζει τα ορίσματα της main. Πετάει IllegalArgumentException με κατανοητό μήνυμα αν κάτι
   * λείπει.
   */
  public static RunConfig parse(String[] args) {
    Map<String, String> options = new LinkedHashMap<>();
    boolean lenient = false;
    for (int i = 0; i < args.length; i++) {
      String key = args[i];
      if (key.equals("--lenient")) { // σημαία χωρίς τιμή: αρκεί να υπάρχει
        lenient = true;
        continue;
      }
      if (!key.startsWith("--")) {
        throw new IllegalArgumentException("Άγνωστο όρισμα: " + key);
      }
      if (i + 1 >= args.length) {
        throw new IllegalArgumentException("Λείπει τιμή για το " + key);
      }
      options.put(key.substring(2), args[++i]);
    }

    String cc = options.get("cc");
    if (cc == null) {
      throw new IllegalArgumentException("Λείπει το --cc");
    }

    Mode mode =
        switch (options.getOrDefault("mode", "conformance")) {
          case "conformance" -> Mode.CONFORMANCE;
          case "evaluate" -> Mode.EVALUATE;
          default ->
              throw new IllegalArgumentException(
                  "Το --mode πρέπει να είναι conformance ή evaluate");
        };

    Path scenario = options.containsKey("scenario") ? Path.of(options.get("scenario")) : null;
    if (mode == Mode.EVALUATE && scenario == null) {
      throw new IllegalArgumentException("Η λειτουργία evaluate χρειάζεται --scenario");
    }

    long poll = Long.parseLong(options.getOrDefault("poll", "1000"));
    Integer listen = options.containsKey("listen") ? Integer.valueOf(options.get("listen")) : null;
    if (poll <= 0 && listen == null) {
      throw new IllegalArgumentException(
          "Με --poll 0 δεν ρωτάμε τους ανελκυστήρες, οπότε χρειάζεται --listen <port>");
    }

    int repeat = Integer.parseInt(options.getOrDefault("repeat", "1"));
    if (repeat < 1) {
      throw new IllegalArgumentException("Το --repeat πρέπει να είναι τουλάχιστον 1");
    }
    Path csv = options.containsKey("csv") ? Path.of(options.get("csv")) : null;

    return new RunConfig(
        stripSlash(cc),
        parseElevators(options.getOrDefault("elevators", "")),
        mode,
        scenario,
        Duration.ofSeconds(Long.parseLong(options.getOrDefault("timeout", "600"))),
        poll,
        lenient,
        listen,
        repeat,
        csv);
  }

  /** "A=http://h:8081,B=http://h:8082" → {A: http://h:8081, B: http://h:8082} */
  static Map<String, String> parseElevators(String text) {
    Map<String, String> result = new LinkedHashMap<>();
    if (text.isBlank()) {
      return result;
    }
    for (String pair : text.split(",")) {
      String[] parts = pair.split("=", 2);
      if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
        throw new IllegalArgumentException(
            "Λάθος μορφή στο --elevators: " + pair + " (περιμένω A=url)");
      }
      result.put(parts[0].trim(), stripSlash(parts[1].trim()));
    }
    return result;
  }

  private static String stripSlash(String url) {
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }
}
