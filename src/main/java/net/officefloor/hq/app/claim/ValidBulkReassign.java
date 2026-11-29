package net.officefloor.hq.app.claim;

import java.util.List;

/** A checked bulk move: the sheet, the user, the distinct selected claim ids and the person they move to. */
public record ValidBulkReassign(String sheetId, String user, List<Long> claimIds, long toPersonId) {
}
