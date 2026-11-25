package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated generate request: from-date (null for the sheet's today) and to-date. */
public record ValidGeneratePeriods(LocalDate from, LocalDate to) {
}
