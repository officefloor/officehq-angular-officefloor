package net.officefloor.hq.app.person;

/**
 * A person on a sheet as the screen sees it; version goes up by one each time they are saved.
 * statementCount is how many statements were taken for them; statedTotal the last statement's
 * due-total (two decimals; null when none was taken or it was n/a) and statementDate its date
 * (yyyy-mm-dd, the sheet's today when it was taken; null when none was taken).
 */
public record Person(long id, String name, String grade, long version, long statementCount, String statedTotal,
        String statementDate) {
}
