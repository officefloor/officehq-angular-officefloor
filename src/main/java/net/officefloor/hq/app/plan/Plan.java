package net.officefloor.hq.app.plan;

/** A plan as the screen shows it: its id, its person, amount (two decimals), start (ISO), every N
 *  days or monthly on a day of the month (the other null), end (ISO) and how many claims it has made
 *  so far, and its next dates: the first five plan dates after the sheet's today and on or before the end,
 *  comma and space separated (dates a pause skips left out), whether it is paused now, and its amount
 *  changes, oldest first, each as "<date> amount=<amount>", and the descendant sheet it makes its
 *  claims on (null for its own sheet). */
public record Plan(long id, long personId, String amount, String start, Integer every, Integer day, String end,
        int generated, String nextDates, boolean paused,
        java.util.List<String> changes, String targetSheet) {

    /** A span when the plan was paused: dates on or after from and before to (null while still
     *  paused) are skipped. */
    public record Pause(java.time.LocalDate from, java.time.LocalDate to) {
        public boolean covers(java.time.LocalDate d) {
            return !d.isBefore(from) && (to == null || d.isBefore(to));
        }
    }

    /** Whether any of the pauses skips the date. */
    public static boolean skipped(java.util.List<Pause> pauses, java.time.LocalDate d) {
        for (Pause p : pauses) if (p.covers(d)) return true;
        return false;
    }
}
