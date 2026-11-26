package net.officefloor.hq.app.sheet;

import java.util.List;

/** Body of a bulk re-date: the ids of the selected claims (any order) and their new date (yyyy-MM-dd). */
public record BulkRedateRequest(List<Long> claimIds, String date) {
}
