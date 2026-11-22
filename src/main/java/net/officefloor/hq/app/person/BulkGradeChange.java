package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.Set;

/** A validated bulk grade: the selected people's ids, the grade, and its from-date (null: the sheet's today). */
public record BulkGradeChange(String sheetId, String user, Set<Long> personIds, String grade, LocalDate gradeFrom) {
}
