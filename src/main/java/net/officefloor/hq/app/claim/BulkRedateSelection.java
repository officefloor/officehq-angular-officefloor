package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;

/** The bound selection of a bulk re-date: the distinct selected claim ids and the new date (null for the sheet's today). */
public record BulkRedateSelection(List<Long> claimIds, LocalDate date) {
}
