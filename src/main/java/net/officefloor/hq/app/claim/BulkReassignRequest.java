package net.officefloor.hq.app.claim;

import java.util.List;

/** Body of a bulk move: the ids of the selected claims and the id of the person they move to. */
public record BulkReassignRequest(List<Long> claimIds, String toPersonId) {
}
