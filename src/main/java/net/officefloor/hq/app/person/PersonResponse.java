package net.officefloor.hq.app.person;

/**
 * A person as the screen shows it, with the version an edit of it must name, how many statements
 * have been taken of them, the last statement's due-total and date (null before the first), and the
 * date they are retired from (null when not retired), and whether they are on hold.
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, String retiredFrom, boolean held) {
}
