package net.officefloor.hq.app.sheet;

import java.util.List;

/** The body of a bulk hold: the ids of the selected people, the from-date (blank = today) and an optional to-date. */
public record BulkHoldRequest(List<Long> personIds, String from, String to) {
}
