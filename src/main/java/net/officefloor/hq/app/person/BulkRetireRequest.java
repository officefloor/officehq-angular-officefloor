package net.officefloor.hq.app.person;

import java.util.List;

/** Request body to retire several people together: who is acting, the ids of the selected people,
 * and the date (yyyy-mm-dd) they retire from (blank: the sheet's today). */
public record BulkRetireRequest(String user, List<String> personIds, String from) {
}
