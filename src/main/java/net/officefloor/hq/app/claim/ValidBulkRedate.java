package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;

/** A checked bulk re-date: the sheet, the user, the distinct selected claim ids and their new date. */
public record ValidBulkRedate(String sheetId, String user, List<Long> claimIds, LocalDate date) {
}
