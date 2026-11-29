package net.officefloor.hq.app.claim;

import java.util.List;

/** A checked bulk settle: the sheet, the user and the distinct selected claim ids. */
public record ValidBulkSettle(String sheetId, String user, List<Long> claimIds) {
}
