package net.officefloor.hq.app.sheet;

import java.util.List;

/** The body of a bulk retire: the ids of the selected people and the retirement date (blank = today). */
public record BulkRetireRequest(List<Long> personIds, String date) {
}
