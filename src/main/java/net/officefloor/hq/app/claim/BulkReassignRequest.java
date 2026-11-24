package net.officefloor.hq.app.claim;

import java.util.List;

/** The body of a bulk move: the ids of the selected claims, the person they move to, and the user. */
public record BulkReassignRequest(List<Long> claimIds, Long personId, String user) {
}
