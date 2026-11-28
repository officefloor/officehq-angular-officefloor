package net.officefloor.hq.app.claim;

import java.util.List;

/** Who moves the selected claims, which claims (by id), and the person on the sheet they move to. */
public record BulkReassignRequest(String by, List<Long> claimIds, Long personId) {
}
