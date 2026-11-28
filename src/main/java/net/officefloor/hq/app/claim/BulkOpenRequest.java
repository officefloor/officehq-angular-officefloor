package net.officefloor.hq.app.claim;

import java.util.List;

/** Who opens the selected claims, and which claims (by id). */
public record BulkOpenRequest(String by, List<Long> claimIds) {
}
