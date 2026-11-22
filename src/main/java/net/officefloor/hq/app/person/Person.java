package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A person as stored on a sheet: how many statements were taken, and the last one's due-total (null: n/a or none) and date (null: none). */
/** {@code grade}: the grade in force on the sheet's today; {@code grades}: every grade recorded, each from its date. */
/** {@code held}: while true, their OPEN claims count in no live total. */
/** {@code patronIds}: the ids of the people on the sheet named as their patrons. */
/** {@code retiredFrom}: null when not retired; a person with one set counts as retired at once. */
public record Person(long id, String sheetId, String name, String grade, long version, int statementCount,
        BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, boolean held, List<Long> patronIds,
        List<GradeFrom> grades) {
    public boolean retired() {
        return retiredFrom != null;
    }

    /** The grade in force on a date: the one with the latest from-date on or before it. */
    public String gradeOn(LocalDate date) {
        GradeFrom best = null;
        for (GradeFrom g : grades) {
            if (g.from() != null && date != null && g.from().isAfter(date)) continue;
            if (best == null || (best.from() != null ? g.from() != null && g.from().isAfter(best.from()) : g.from() != null)) {
                best = g;
            }
        }
        return best == null ? grade : best.grade();
    }
}
