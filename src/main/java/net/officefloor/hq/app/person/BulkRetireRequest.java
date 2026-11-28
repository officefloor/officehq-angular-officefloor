package net.officefloor.hq.app.person;

import java.util.List;

/** Who retires the selected people, which people (by id), and the date they are retired from (yyyy-mm-dd; blank: the sheet's today). */
public record BulkRetireRequest(String by, List<Long> personIds, String from) {
}
