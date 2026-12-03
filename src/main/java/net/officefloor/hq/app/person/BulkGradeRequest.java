package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/**
 * Body of a bulk grade: the signed-in user, the grade (one of the sheet's grades), the date (yyyy-mm-dd) it applies
 * from (blank or null: the sheet's today) and the ids of the selected people.
 */
public record BulkGradeRequest(@NotBlank String user, String grade, String from, List<Long> personIds) {
}
