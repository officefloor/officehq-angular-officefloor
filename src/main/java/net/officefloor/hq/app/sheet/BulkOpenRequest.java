package net.officefloor.hq.app.sheet;

import java.util.List;

/** Body of a bulk open: the ids of the selected claims (any order). */
public record BulkOpenRequest(List<Long> claimIds) {
}
