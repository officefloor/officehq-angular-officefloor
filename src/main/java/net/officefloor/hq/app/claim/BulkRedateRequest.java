package net.officefloor.hq.app.claim;

import java.util.List;

/** The body of a bulk re-date: the ids of the selected claims, the new date (yyyy-mm-dd), and the user. */
public record BulkRedateRequest(List<Long> claimIds, String date, String user) {
}
