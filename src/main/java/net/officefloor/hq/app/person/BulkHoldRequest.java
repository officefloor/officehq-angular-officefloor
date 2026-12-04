package net.officefloor.hq.app.person;

import java.util.List;

/** Body of a bulk hold: the ids of the selected people, the from-date (blank: the sheet's today) and optional to-date. */
public record BulkHoldRequest(List<Long> ids, String from, String to) {
}
