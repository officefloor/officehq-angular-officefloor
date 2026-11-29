package net.officefloor.hq.app.claim;

import java.util.List;

/** A checked bulk open: the sheet, the user and the distinct selected claim ids. */
public record ValidBulkOpen(String sheetId, String user, List<Long> claimIds) {
}
