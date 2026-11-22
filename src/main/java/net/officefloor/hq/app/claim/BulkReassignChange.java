package net.officefloor.hq.app.claim;

import java.util.List;

/** A validated bulk move: the sheet, who is acting, the person they go to and the selected claim ids. */
public record BulkReassignChange(String sheetId, String user, long personId, List<String> claimIds) {
}
