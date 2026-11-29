package net.officefloor.hq.app.claim;

import java.util.List;

/** Body of a bulk move: the signed-in user, the ids of the selected claims and the person they move to. */
public record BulkReassignRequest(String user, List<Long> claimIds, Long personId) {
}
