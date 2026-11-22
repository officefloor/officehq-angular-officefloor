package net.officefloor.hq.app.claim;

import java.util.List;

/** Request body to void several claims: who is acting, the void reason (chosen from the sheet's list; blank: none) and the selected claim ids. */
public record BulkVoidRequest(String user, String reason, List<String> claimIds) {
}
