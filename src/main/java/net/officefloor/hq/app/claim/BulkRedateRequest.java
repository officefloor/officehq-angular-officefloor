package net.officefloor.hq.app.claim;

import java.util.List;

/** Who re-dates the selected claims, which claims (by id), and their new date (yyyy-mm-dd). */
public record BulkRedateRequest(String by, List<Long> claimIds, String date) {
}
