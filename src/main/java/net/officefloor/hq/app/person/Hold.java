package net.officefloor.hq.app.person;

/** One hold on a person: from its from-date to its to-date (yyyy-mm-dd, inclusive). A null
 *  from-date reaches back to the beginning of time; a null to-date leaves the hold open-ended. */
public record Hold(String from, String to) implements java.io.Serializable {

    /** True when {@code date} (yyyy-mm-dd) falls within the hold. */
    public boolean covers(String date) {
        if (date == null) return false;
        return (from == null || from.compareTo(date) <= 0) && (to == null || to.compareTo(date) >= 0);
    }
}
