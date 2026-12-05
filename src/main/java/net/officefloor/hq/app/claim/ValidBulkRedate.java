package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;

/** A bulk re-date read from the body: the selected claim ids and their new date. */
public record ValidBulkRedate(List<String> ids, LocalDate date) {
}
