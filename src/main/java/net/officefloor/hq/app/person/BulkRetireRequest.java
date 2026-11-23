package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.List;

/** Body of a bulk retire: the ids of the selected people and the date they are retired from
 *  (yyyy-MM-dd; blank: the sheet's today). {@code fromDate} is the checked date (null when blank),
 *  set by {@link ValidateBulkRetire}. */
public record BulkRetireRequest(List<Long> personIds, String from, LocalDate fromDate) {
}
