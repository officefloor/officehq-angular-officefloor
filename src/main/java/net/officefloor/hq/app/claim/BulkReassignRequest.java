package net.officefloor.hq.app.claim;

import java.util.List;

/** Body of a bulk reassign: the ids of the selected claims and the person to move them to. */
public record BulkReassignRequest(List<Long> ids, Long personId) {
}
