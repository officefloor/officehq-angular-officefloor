package net.officefloor.hq.app.person;

/**
 * A person on a sheet as the screen sees it; version goes up by one each time they are saved.
 * grade is the grade in force on the sheet's today; grades every grade recorded for them, each from
 * a date (the first from the start), by from-date. statementCount is how many statements were taken
 * for them; statedTotal the last statement's due-total (two decimals; null when none was taken or it
 * was n/a) and statementDate its date (yyyy-mm-dd, the sheet's today when it was taken; null when
 * none was taken). retiredFrom is the date they are retired from (yyyy-mm-dd); null when not retired
 * — set at all, they count as retired. held is whether they have any hold; holds their holds, oldest first:
 * their OPEN and PENDING claims dated within a hold, unless bound by a statement, count in no live total. terms are their own terms (whole days; null: none). patronIds are the ids of the other people on the sheet they have named as
 * their patrons, in the order named. contact is their contact (trimmed, lower-cased); null: none. aliases are their
 * aliases (trimmed), sorted as names are compared. clashing is whether their name or an alias is also a name or
 * alias on another sheet of the sheet's tree (its ancestors and descendants). origin is the sheet they were
 * transferred from; null when they were not transferred here. retirements are their past retirements (each from
 * the date retired from to the day unretired), oldest first. tags are their tags,
 * sorted and comma separated (no spaces); null: none. snapshots are their snapshot lines, one per SNAPSHOT
 * written for them, oldest first, as "<the day being left> <due-total>". statements are their statement lines,
 * one per statement still standing (a cancelled one is gone), in the order taken,
 * as "<statement date> <due-total>" (n/a when it had none). flagReason and flagUntil are a steward's flag (null: none):
 * while the sheet's today is on or before flagUntil (yyyy-mm-dd) only a steward may open a claim of theirs.
 * approver is the user who may approve or reject their PENDING claims as a steward may (null: none).
 */
public record Person(long id, String name, String grade, long version, long statementCount, String statedTotal,
        String statementDate, String retiredFrom, boolean held,
        java.util.List<Long> patronIds, java.util.List<GradeFrom> grades, java.util.List<HoldSpan> holds,
        Integer terms, String contact, java.util.List<String> aliases, boolean clashing,
        String origin, java.util.List<RetirementSpan> retirements, String tags,
        java.util.List<String> snapshots, java.util.List<String> statements, String flagReason, String flagUntil, String approver) {

    /** Whether their flag is in force on the sheet's today (yyyy-mm-dd): set, and today is on or before its until-date. */
    public boolean flaggedOn(String today) {
        return flagReason != null && flagUntil != null && today != null && today.compareTo(flagUntil) <= 0;
    }

    /** Whether a claim of this person dated on the date (yyyy-mm-dd) falls within one of their holds. */
    public boolean heldOn(String date) {
        return HoldSpan.anyCovers(holds, date);
    }

    /** Whether their retirement date is reached on the sheet's today (yyyy-mm-dd): retired from it or before. */
    public boolean retiredOn(String today) {
        return retiredFrom != null && today != null && retiredFrom.compareTo(today) <= 0;
    }

    /**
     * Whether their OPEN or PENDING claim dated on the date is kept out of the live totals on the sheet's
     * today: dated within a hold, or their retirement date is reached (a bound claim is never kept out).
     */
    public boolean heldOn(String date, String today) {
        return heldOn(date) || retiredOn(today);
    }

    /** Whether a claim dated on the date (yyyy-mm-dd) falls after the from and before the to of a past retirement. */
    public boolean inPastRetirement(String date) {
        return retirements != null && retirements.stream().anyMatch(r -> r.excludes(date));
    }
}
