package net.officefloor.hq.app.sheet;

import java.util.List;

/** The body of a bulk void: the ids of the selected claims and the void reason (blank for none). */
public record BulkVoidRequest(List<Long> claimIds, String reason) {
}
