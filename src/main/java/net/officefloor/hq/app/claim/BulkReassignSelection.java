package net.officefloor.hq.app.claim;

import java.util.List;

/** The bound selection of a bulk move: the distinct selected claim ids and the person they move to. */
public record BulkReassignSelection(List<Long> claimIds, long toPersonId) {
}
