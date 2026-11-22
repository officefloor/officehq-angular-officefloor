package net.officefloor.hq.app.claim;

import java.util.List;

/** A validated bulk open: the sheet, who is acting and the selected claim ids. */
public record BulkOpenChange(String sheetId, String user, List<String> claimIds) {
}
