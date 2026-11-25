package net.officefloor.hq.app.person;

/** A person on a sheet, as the screen shows it: its id, name, grade (A, B or C) in force on the
 *  sheet's today, the version of it that is stored (raised by one on every edit) and the date they
 *  are retired from (yyyy-mm-dd; null when not retired), whether they have any hold, the ids of the
 *  people they have named as patrons, in the order named, every grade recorded for them with its
 *  from-date (the first one null), and their holds in the order placed (their OPEN claims dated
 *  within a hold, unless bound by a statement, count in no live total), and their own terms in days
 *  (null for none), and their contact (trimmed, lower-cased; null for none), and their aliases
 *  (trimmed, sorted as names are compared), and whether their name or an alias is a name or alias
 *  on another sheet of the sheet's tree (people who clashed before the rule came in), and the id of
 *  the sheet they were transferred from (null for anyone not transferred), and their past
 *  retirements (each ended by unretiring them), oldest first, and their tags (sorted; empty when none),
 *  and every record of their own terms with its from-date (the one from the beginning of time first,
 *  null from-date). {@code terms} is the record in force on the sheet's today. And the reason and
 *  until-date (yyyy-mm-dd) of a steward's flag on them (both null when never flagged). And the user name of
 *  their approver, who may approve or reject their PENDING claims as a steward may (null for none). */
public record Person(long id, String name, String grade, long version, String retiredFrom, boolean held,
        java.util.List<Long> patrons, java.util.List<GradeFrom> grades, java.util.List<Hold> holds, Integer terms,
        String contact, java.util.List<String> aliases, boolean clashing, String origin,
        java.util.List<Retirement> retirements, java.util.List<String> tags,
        java.util.List<TermsFrom> termsDated, String flagReason, String flagUntil, String approver) implements java.io.Serializable {

    /** The grade in force on {@code date} (yyyy-mm-dd). */
    public String gradeOn(String date) {
        String g = GradeFrom.on(grades, date);
        return g == null ? grade : g;
    }

    /** The person's own terms in force on {@code date} (yyyy-mm-dd); null when none. */
    public Integer termsOn(String date) {
        return termsDated == null ? terms : TermsFrom.on(termsDated, date);
    }

    /** True when the person's flag is in force on {@code date} (yyyy-mm-dd): on or before its until-date. */
    public boolean flaggedOn(String date) {
        return flagReason != null && flagUntil != null && date != null && date.compareTo(flagUntil) <= 0;
    }

    /** True when one of the person's holds covers {@code date} (yyyy-mm-dd). */
    public boolean heldOn(String date) {
        if (holds == null) return false;
        for (Hold h : holds) if (h.covers(date)) return true;
        return false;
    }

    /** True when the person is retired on {@code today}: retired from a date on or before it. From
     *  then their OPEN and PENDING claims, unless bound by a statement, count in no live total. */
    public boolean retiredOn(java.time.LocalDate today) {
        return retiredFrom != null && today != null && !today.isBefore(java.time.LocalDate.parse(retiredFrom));
    }
}
