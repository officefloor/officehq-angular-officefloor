package net.officefloor.hq.app.claim;

import java.util.List;

/** Who voids the selected claims, which claims (by id), and the void reason (needed while the sheet has some). */
public record BulkVoidRequest(String by, List<Long> claimIds, String reason) {
}
