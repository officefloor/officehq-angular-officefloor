package net.officefloor.hq.app.sheet;

import java.util.List;

/** The body of a bulk grade: the ids of the selected people, the grade and its from-date (blank = today). */
public record BulkGradeRequest(List<Long> personIds, String grade, String from) {
}
