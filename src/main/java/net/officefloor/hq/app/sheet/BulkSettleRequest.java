package net.officefloor.hq.app.sheet;

import java.util.List;

/** The body of a bulk settle: the ids of the selected claims. */
public record BulkSettleRequest(List<Long> claimIds) {
}
