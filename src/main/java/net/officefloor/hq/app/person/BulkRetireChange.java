package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.Set;

/** A validated bulk retire: the selected people's ids and the date they retire from (null: the sheet's today). */
public record BulkRetireChange(String sheetId, String user, Set<Long> personIds, LocalDate from) {
}
