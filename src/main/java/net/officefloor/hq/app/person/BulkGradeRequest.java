package net.officefloor.hq.app.person;

import java.util.List;

/** The body of a bulk grade: the ids of the selected people, the grade, its from-date (yyyy-mm-dd;
 *  blank for the sheet's today) and the user. */
public record BulkGradeRequest(List<Long> personIds, String grade, String gradeFrom, String user) {
}
