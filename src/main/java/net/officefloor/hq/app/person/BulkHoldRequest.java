package net.officefloor.hq.app.person;

import java.util.List;

/** The body of a bulk hold: the ids of the selected people, the from-date (yyyy-mm-dd; blank for the
 *  sheet's today), an optional to-date and the user. */
public record BulkHoldRequest(List<Long> personIds, String from, String to, String user) {
}
