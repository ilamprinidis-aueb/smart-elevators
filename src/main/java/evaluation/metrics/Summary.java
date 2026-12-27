package evaluation.metrics;

/**
 * Μέσος όρος, τυπική απόκλιση, ελάχιστο και μέγιστο μιας μετρικής πάνω σε πολλές εκτελέσεις. Τιμές
 * NaN (π.χ. ο CC δεν έδωσε metrics σε μια εκτέλεση) δεν μετράνε.
 */
public record Summary(int count, double mean, double stdDev, double min, double max) {

  /** Υπολογίζει τη σύνοψη από τις τιμές μιας μετρικής, μία ανά εκτέλεση. */
  public static Summary of(double... values) {
    int n = 0;
    double sum = 0;
    double min = Double.POSITIVE_INFINITY;
    double max = Double.NEGATIVE_INFINITY;
    for (double v : values) {
      if (Double.isNaN(v)) {
        continue;
      }
      n++;
      sum += v;
      min = Math.min(min, v);
      max = Math.max(max, v);
    }
    if (n == 0) {
      return new Summary(0, Double.NaN, Double.NaN, Double.NaN, Double.NaN);
    }
    double mean = sum / n;
    double squares = 0;
    for (double v : values) {
      if (!Double.isNaN(v)) {
        squares += (v - mean) * (v - mean);
      }
    }
    // Τυπική απόκλιση δείγματος (διαιρούμε με n-1). Με μία μόνο εκτέλεση δεν ορίζεται, οπότε 0.
    double stdDev = n > 1 ? Math.sqrt(squares / (n - 1)) : 0;
    return new Summary(n, mean, stdDev, min, max);
  }
}
