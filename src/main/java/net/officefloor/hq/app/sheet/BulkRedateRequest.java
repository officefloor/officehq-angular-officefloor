package net.officefloor.hq.app.sheet;

import java.util.List;

/** The body of a bulk re-date: the ids of the selected claims and their new date (yyyy-mm-dd). */
public record BulkRedateRequest(List<Long> claimIds, String date) {
}
