package net.officefloor.hq.app.claim;

import java.util.List;

/** A checked bulk void: the sheet, the user, the distinct selected claim ids and the reason given (blank for none). */
public record ValidBulkVoid(String sheetId, String user, List<Long> claimIds, String reason) {
}
