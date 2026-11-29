package net.officefloor.hq.app.person;

import java.util.List;

/** Body of a bulk grade: the signed-in user, the selected people's ids, the grade and its from-date (yyyy-mm-dd; blank for the sheet's today). */
public record BulkGradeRequest(String user, List<Long> personIds, String grade, String from) {
}
