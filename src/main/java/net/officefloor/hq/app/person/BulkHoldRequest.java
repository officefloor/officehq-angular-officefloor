package net.officefloor.hq.app.person;

import java.util.List;

/** Request body to hold several people together: who is acting, the ids of the selected people, and the hold's
 * from-date (blank: the sheet's today) and optional to-date. */
public record BulkHoldRequest(String user, List<String> personIds, String from, String to) {
}
