package net.officefloor.hq.app.claim;

import java.util.List;

/** Request body to re-date several claims: who is acting, the new date (yyyy-mm-dd; blank: the sheet's today) and the selected claim ids. */
public record BulkRedateRequest(String user, String date, List<String> claimIds) {
}
