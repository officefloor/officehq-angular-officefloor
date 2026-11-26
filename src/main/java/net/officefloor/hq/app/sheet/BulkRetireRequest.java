package net.officefloor.hq.app.sheet;

import java.util.List;

/** Body of a bulk retire: the ids of the selected people (any order) and the date they are retired from
 *  ({@code from}, yyyy-MM-dd; blank: the sheet's today). */
public record BulkRetireRequest(List<Long> personIds, String from) {
}
