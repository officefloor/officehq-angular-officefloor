package net.officefloor.hq.app.sheet;

import java.util.List;

/** Body of a bulk reassign: the ids of the selected claims (any order) and the person to move them to. */
public record BulkReassignRequest(List<Long> claimIds, Long personId) {
}
