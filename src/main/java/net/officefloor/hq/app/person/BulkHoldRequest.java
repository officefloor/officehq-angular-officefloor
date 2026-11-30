package net.officefloor.hq.app.person;

import java.util.List;

/** Body of a bulk hold: the signed-in user, the selected people's ids, the from-date (blank for the sheet's today) and the to-date (blank for none). */
public record BulkHoldRequest(String user, List<Long> personIds, String from, String to) {
}
