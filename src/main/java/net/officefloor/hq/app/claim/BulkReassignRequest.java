package net.officefloor.hq.app.claim;

import java.util.List;

/** Request body to move several claims to one person: who is acting, the person (id) and the selected claim ids. */
public record BulkReassignRequest(String user, String personId, List<String> claimIds) {
}
