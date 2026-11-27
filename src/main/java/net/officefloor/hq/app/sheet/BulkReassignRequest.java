package net.officefloor.hq.app.sheet;

import java.util.List;

/** The body of a bulk move: the ids of the selected claims and the id of the person they move to. */
public record BulkReassignRequest(List<Long> claimIds, Long personId) {
}
