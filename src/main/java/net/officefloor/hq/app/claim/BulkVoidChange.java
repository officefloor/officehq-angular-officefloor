package net.officefloor.hq.app.claim;

import java.util.List;

/** A validated bulk void: the sheet, who is acting, the chosen reason (null: none) and the selected claim ids. */
public record BulkVoidChange(String sheetId, String user, String reason, List<String> claimIds) {
}
