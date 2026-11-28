package net.officefloor.hq.app.person;

import java.util.List;

/**
 * Who gives the selected people a grade, which people (by id), the grade (A, B or C) and the date it
 * applies from (yyyy-mm-dd; blank: the sheet's today).
 */
public record BulkGradeRequest(String by, List<Long> personIds, String grade, String from) {
}
