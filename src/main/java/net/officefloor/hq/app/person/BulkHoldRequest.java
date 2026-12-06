package net.officefloor.hq.app.person;

import java.util.List;

/** The body of a bulk hold: the ids of the selected people, the from-date (blank: the sheet's today) and the to-date (blank: open-ended), yyyy-mm-dd. */
public record BulkHoldRequest(List<String> ids, String from, String to) {
}
