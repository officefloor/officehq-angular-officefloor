package net.officefloor.hq.app.person;

import java.util.List;

/** The body of a bulk grade: the ids of the selected people, the grade, and its from-date (yyyy-mm-dd; blank: the sheet's today). */
public record BulkGradeRequest(List<String> ids, String grade, String from) {
}
