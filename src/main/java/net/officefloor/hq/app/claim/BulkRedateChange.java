package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;

/** A validated bulk re-date: the sheet, who is acting, the new date and the selected claim ids. */
public record BulkRedateChange(String sheetId, String user, LocalDate date, List<String> claimIds) {
}
