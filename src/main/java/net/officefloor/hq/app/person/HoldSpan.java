package net.officefloor.hq.app.person;

import java.util.List;

/** A hold on a person from a date to a date (yyyy-mm-dd, both inclusive); null from: the start, null to: open-ended. */
public record HoldSpan(String from, String to) {

    /** Whether the date (yyyy-mm-dd) falls within this hold. */
    public boolean covers(String date) {
        return (from == null || from.compareTo(date) <= 0) && (to == null || to.compareTo(date) >= 0);
    }

    /** Whether the date falls within any of the holds. */
    public static boolean anyCovers(List<HoldSpan> holds, String date) {
        for (HoldSpan h : holds) {
            if (h.covers(date)) {
                return true;
            }
        }
        return false;
    }
}
