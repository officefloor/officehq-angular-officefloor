package net.officefloor.hq.app.claim;

import java.util.List;

/** Body of a bulk void: the ids of the selected claims and the void reason chosen (when the sheet has void reasons). */
public record BulkVoidRequest(List<Long> ids, String reason) {
}
