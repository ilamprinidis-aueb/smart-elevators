package evaluation.api;

/**
 * Ο "φάκελος" κάθε απάντησης REST.
 * Εκτός από το σώμα (body) κρατάμε τον κωδικό HTTP, το ακατέργαστο κείμενο και τον χρόνο απόκρισης,
 * γιατί τα χρειάζεται ο έλεγχος συμμόρφωσης και οι μετρήσεις.
 *
 * @param httpCode  κωδικός HTTP, ή -1 αν δεν ήρθε καθόλου απάντηση (π.χ. ο server δεν τρέχει)
 * @param body      η απάντηση ως Java αντικείμενο, ή null αν δεν μπόρεσε να διαβαστεί
 * @param rawBody   το κείμενο όπως ήρθε (ή το μήνυμα σφάλματος όταν httpCode == -1)
 * @param latencyMs πόσα ms πήρε η απάντηση
 */
public record ApiResult<T>(int httpCode, T body, String rawBody, long latencyMs) {

    public boolean isOk() {
        return httpCode == 200;
    }
}
