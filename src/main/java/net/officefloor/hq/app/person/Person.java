package net.officefloor.hq.app.person;

import java.time.LocalDate;

/**
 * A person on a sheet, as stored, with the version its last edit gave it, how many statements were
 * taken of them, and the last statement's due-total (two decimals or n/a) and date (null before any).
 */
public record Person(long id, String sheetId, String name, String grade, long version, int statementCount,
        String statedTotal, LocalDate statementDate) {
}
