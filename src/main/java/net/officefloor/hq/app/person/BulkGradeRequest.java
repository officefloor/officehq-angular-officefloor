package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.List;

/** Body of a bulk grade: the ids of the selected people, the grade (A, B or C) and its from-date
 *  (yyyy-MM-dd; blank: the sheet's today). {@code fromDate} is the checked from-date (null when
 *  blank), set by {@link ValidateBulkGrade}. */
public record BulkGradeRequest(List<Long> personIds, String grade, String from, LocalDate fromDate) {
}
