package net.officefloor.hq.app.person;

import java.util.List;

/** Body of a bulk grade: the ids of the selected people, the grade and its from-date (blank: the sheet's today). */
public record BulkGradeRequest(List<Long> ids, String grade, String gradeFrom) {
}
