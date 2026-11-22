package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A person as stored on a sheet: how many statements were taken, and the last one's due-total (null: n/a or none) and date (null: none). */
public record Person(long id, String sheetId, String name, String grade, long version, int statementCount,
        BigDecimal statedTotal, LocalDate statementDate) {
}
