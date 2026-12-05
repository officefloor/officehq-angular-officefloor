package net.officefloor.hq.app.claim;

import java.util.List;

/** The body of a bulk reassign: the ids of the selected claims and the person (by id) they move to. */
public record BulkReassignRequest(List<String> ids, String personId) {
}
