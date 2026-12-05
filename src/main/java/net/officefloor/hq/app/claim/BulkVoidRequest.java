package net.officefloor.hq.app.claim;

import java.util.List;

/** The body of a bulk void: the ids of the selected claims and the void reason (blank when none). */
public record BulkVoidRequest(List<String> ids, String reason) {
}
