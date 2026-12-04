package net.officefloor.hq.app.person;

import java.util.List;

/** Body of a bulk retire: the ids of the selected people and the date retired from (blank: the sheet's today). */
public record BulkRetireRequest(List<Long> ids, String from) {
}
