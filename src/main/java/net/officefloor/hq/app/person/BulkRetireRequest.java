package net.officefloor.hq.app.person;

import java.util.List;

/** The body of a bulk retire: the ids of the selected people and the date they retire from (yyyy-mm-dd; blank: the sheet's today). */
public record BulkRetireRequest(List<String> ids, String from) {
}
