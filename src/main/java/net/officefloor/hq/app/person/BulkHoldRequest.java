package net.officefloor.hq.app.person;

import java.util.List;

/** Body of a bulk hold: the ids of the selected people, the hold's from-date (yyyy-MM-dd; blank: the
 *  sheet's today) and its optional to-date (yyyy-MM-dd; blank: open-ended). */
public record BulkHoldRequest(List<Long> personIds, String from, String to) {
}
