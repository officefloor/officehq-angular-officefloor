package net.officefloor.hq.app.sheet;

import java.util.List;

/** Body of a bulk hold: the ids of the selected people (any order), the hold's from-date ({@code from}, yyyy-MM-dd;
 *  blank: the sheet's today) and its to-date ({@code to}, yyyy-MM-dd; blank: no end). */
public record BulkHoldRequest(List<Long> personIds, String from, String to) {
}
