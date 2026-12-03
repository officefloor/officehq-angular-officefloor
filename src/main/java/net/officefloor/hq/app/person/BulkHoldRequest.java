package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/**
 * Body of a bulk hold: the signed-in user, the from-date (blank or null: the sheet's today), the optional to-date
 * (blank or null: without end) and the ids of the selected people.
 */
public record BulkHoldRequest(@NotBlank String user, String from, String to, List<Long> personIds) {
}
