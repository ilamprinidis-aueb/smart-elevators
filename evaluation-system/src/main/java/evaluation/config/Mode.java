package evaluation.config;

/** Οι δύο λειτουργίες του TS. */
public enum Mode {
    /** Έλεγχος ότι CC και EC απαντούν όπως ορίζει το api-specification.md. */
    CONFORMANCE,
    /** Εκτέλεση σεναρίου με επιβάτες και μέτρηση απόδοσης. */
    EVALUATE
}
