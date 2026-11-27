package net.officefloor.hq.app.person;

/**
 * A person as the screen reads it, with the version an edit of it must name, and their statements:
 * how many were taken, and the last one's due-total (two decimals; "n/a" when it had none; null before
 * the first) and date (yyyy-mm-dd; null before the first), and the date they are retired from
 * (yyyy-mm-dd; null when not retired: a date set means retired at once, whatever the date), and
 * whether they are on hold (their OPEN claims then count in no live total).
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, String retiredFrom, boolean held) {

    /** A person with no statement taken yet. */
    public PersonResponse(long id, String name, String grade, long version) {
        this(id, name, grade, version, 0, null, null, null, false);
    }
}
