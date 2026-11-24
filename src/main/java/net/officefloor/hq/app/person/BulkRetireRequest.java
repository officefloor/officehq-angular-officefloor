package net.officefloor.hq.app.person;

import java.util.List;

/** The body of a bulk retire: the ids of the selected people, the date they are retired from
 *  (yyyy-mm-dd; blank for the sheet's today) and the user. */
public record BulkRetireRequest(List<Long> personIds, String date, String user) {
}
