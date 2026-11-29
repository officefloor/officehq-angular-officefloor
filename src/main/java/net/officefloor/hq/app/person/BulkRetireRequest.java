package net.officefloor.hq.app.person;

import java.util.List;

/** Body of a bulk retire: the signed-in user, the selected people's ids and the date (yyyy-mm-dd; blank for the sheet's today). */
public record BulkRetireRequest(String user, List<Long> personIds, String from) {
}
