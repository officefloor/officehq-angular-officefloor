package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A person as stored on a sheet: how many statements were taken, and the last one's due-total (null: n/a or none) and date (null: none). */
/** {@code held}: while true, their OPEN claims count in no live total. */
/** {@code patronIds}: the ids of the people on the sheet named as their patrons. */
/** {@code retiredFrom}: null when not retired; a person with one set counts as retired at once. */
public record Person(long id, String sheetId, String name, String grade, long version, int statementCount,
        BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, boolean held, List<Long> patronIds) {
    public boolean retired() {
        return retiredFrom != null;
    }
}
