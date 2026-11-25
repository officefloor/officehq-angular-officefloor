package net.officefloor.hq.app.sheet;

import java.util.List;

/** Body of a bulk grade: the ids of the selected people (any order), the grade (A, B or C) and the date it applies
 *  from ({@code from}, yyyy-MM-dd; blank: the sheet's today). */
public record BulkGradeRequest(List<Long> personIds, String grade, String from) {
}
