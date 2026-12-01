package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/**
 * Body of a bulk retire: the signed-in user, the date (yyyy-mm-dd) retired from (blank or null: the
 * sheet's today) and the ids of the selected people.
 */
public record BulkRetireRequest(@NotBlank String user, String from, List<Long> personIds) {
}
