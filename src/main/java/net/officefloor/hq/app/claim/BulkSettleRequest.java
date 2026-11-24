package net.officefloor.hq.app.claim;

import java.util.List;

/** The body of a bulk settle: the ids of the selected claims and the user. */
public record BulkSettleRequest(List<Long> claimIds, String user) {
}
