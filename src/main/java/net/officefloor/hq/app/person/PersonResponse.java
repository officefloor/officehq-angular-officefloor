package net.officefloor.hq.app.person;

/**
 * A person as the screen shows it, with the version an edit of it must name, how many statements
 * have been taken of them, and the last statement's due-total and date (null before the first).
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate) {
}
