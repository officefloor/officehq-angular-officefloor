package net.officefloor.hq.app.person;

import java.util.List;

/**
 * A hold on a person from a date to an optional to-date (yyyy-mm-dd, both inclusive); a null from-date
 * runs from the beginning of time, a null to-date without end.
 */
public record HoldFrom(String from, String to) {

    /** Whether a date (yyyy-mm-dd) falls within this hold. */
    public boolean covers(String date) {
        return date != null && (from == null || from.compareTo(date) <= 0) && (to == null || to.compareTo(date) >= 0);
    }

    /** Whether a date (yyyy-mm-dd) falls within any of the holds. */
    public static boolean any(List<HoldFrom> holds, String date) {
        return holds != null && holds.stream().anyMatch(h -> h.covers(date));
    }
}
