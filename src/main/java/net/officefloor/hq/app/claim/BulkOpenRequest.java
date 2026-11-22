package net.officefloor.hq.app.claim;

import java.util.List;

/** Request body to open several claims at once: who is acting and the ids of the selected claims. */
public record BulkOpenRequest(String user, List<String> claimIds) {
}
