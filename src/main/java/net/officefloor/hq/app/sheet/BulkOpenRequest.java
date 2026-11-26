package net.officefloor.hq.app.sheet;

import java.util.List;

/** The body of a bulk open: the ids of the selected claims. */
public record BulkOpenRequest(List<Long> claimIds) {
}
