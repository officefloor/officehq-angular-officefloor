package net.officefloor.hq.app.person;

import java.time.LocalDate;

/**
 * A person on a sheet, as stored, with the version its last edit gave it, how many statements were
 * taken of them, the date they are retired from (null when not retired), and whether they are on hold, the last statement's due-total (two decimals or n/a) and date (null before any).
 */
public record Person(long id, String sheetId, String name, String grade, long version, int statementCount,
        String statedTotal, LocalDate statementDate, LocalDate retiredFrom,
        boolean held) {

    /** Whether a retirement date is set: the person counts as retired at once, whatever the date. */
    public boolean retired() {
        return retiredFrom != null;
    }

    /** The person with their hold set or lifted. */
    public Person withHeld(boolean on) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, on);
    }
}
