package net.officefloor.hq.app.claim;

import java.util.List;

/** Body of a bulk re-date: the ids of the selected claims and their new date (yyyy-mm-dd). */
public record BulkRedateRequest(List<Long> ids, String date) {
}
