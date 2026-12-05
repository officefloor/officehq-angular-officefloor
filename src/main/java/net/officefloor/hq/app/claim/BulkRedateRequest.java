package net.officefloor.hq.app.claim;

import java.util.List;

/** The body of a bulk re-date: the ids of the selected claims and the new date (yyyy-mm-dd). */
public record BulkRedateRequest(List<String> ids, String date) {
}
