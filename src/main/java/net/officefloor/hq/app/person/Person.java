package net.officefloor.hq.app.person;

/**
 * A person on a sheet as the screen sees it; version goes up by one each time they are saved.
 * grade is the grade in force on the sheet's today; grades every grade recorded for them, each from
 * a date (the first from the start), by from-date. statementCount is how many statements were taken
 * for them; statedTotal the last statement's due-total (two decimals; null when none was taken or it
 * was n/a) and statementDate its date (yyyy-mm-dd, the sheet's today when it was taken; null when
 * none was taken). retiredFrom is the date they are retired from (yyyy-mm-dd); null when not retired
 * — set at all, they count as retired. held is whether they are on hold: their OPEN and PENDING claims then
 * count in no live total. patronIds are the ids of the other people on the sheet they have named as
 * their patrons, in the order named.
 */
public record Person(long id, String name, String grade, long version, long statementCount, String statedTotal,
        String statementDate, String retiredFrom, boolean held,
        java.util.List<Long> patronIds, java.util.List<GradeFrom> grades) {
}
