package net.officefloor.hq.app.claim;

import java.util.List;

/** The body of a bulk void: the ids of the selected claims, the void reason (blank for none) and the user. */
public record BulkVoidRequest(List<Long> claimIds, String reason, String user) {
}
