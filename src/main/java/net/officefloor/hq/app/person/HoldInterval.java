package net.officefloor.hq.app.person;

import java.util.List;

/** A hold on a person from a date to an optional date (yyyy-mm-dd, inclusive; to null: open-ended). */
public record HoldInterval(String from, String to) {

    /** Whether a date (yyyy-mm-dd) falls within this hold. */
    public boolean covers(String date) {
        return date != null && date.compareTo(from) >= 0 && (to == null || date.compareTo(to) <= 0);
    }

    /** Whether a date (yyyy-mm-dd) falls within any of the holds. */
    public static boolean any(List<HoldInterval> holds, String date) {
        for (HoldInterval h : holds) if (h.covers(date)) return true;
        return false;
    }
}
