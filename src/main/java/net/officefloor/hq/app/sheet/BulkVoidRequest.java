package net.officefloor.hq.app.sheet;

import java.util.List;

/** Body of a bulk void: the ids of the selected claims (any order) and the void reason chosen (blank for none). */
public record BulkVoidRequest(List<Long> claimIds, String reason) {
}
