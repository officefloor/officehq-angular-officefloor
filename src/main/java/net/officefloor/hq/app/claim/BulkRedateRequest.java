package net.officefloor.hq.app.claim;

import java.util.List;

/** Body of a bulk re-date: the ids of the selected claims and their new date (yyyy-MM-dd, blank for the sheet's today). */
public record BulkRedateRequest(List<Long> claimIds, String date) {
}
