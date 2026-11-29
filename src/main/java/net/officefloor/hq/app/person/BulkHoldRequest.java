package net.officefloor.hq.app.person;

import java.util.List;

/** Who holds the selected people, which people (by id), and the hold's from-date (blank: the sheet's today) and to-date (blank: open-ended). */
public record BulkHoldRequest(String by, List<Long> personIds, String from, String to) {
}
