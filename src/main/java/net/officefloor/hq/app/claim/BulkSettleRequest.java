package net.officefloor.hq.app.claim;

import java.util.List;

/** Who settles the selected claims, and which claims (by id). */
public record BulkSettleRequest(String by, List<Long> claimIds) {
}
