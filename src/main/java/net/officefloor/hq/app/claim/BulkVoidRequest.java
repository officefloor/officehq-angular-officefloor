package net.officefloor.hq.app.claim;

import java.util.List;

/** Body of a bulk void: the signed-in user, the ids of the selected claims and the void reason chosen (blank for none). */
public record BulkVoidRequest(String user, List<Long> claimIds, String reason) {
}
