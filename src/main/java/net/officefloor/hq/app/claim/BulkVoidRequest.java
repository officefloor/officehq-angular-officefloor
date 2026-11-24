package net.officefloor.hq.app.claim;

import java.util.List;

/** Body of a bulk void: the ids of the selected claims and the void reason ('' for none). */
public record BulkVoidRequest(List<Long> claimIds, String reason) {
}
