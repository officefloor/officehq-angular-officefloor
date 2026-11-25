package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated hold: the from-date (null for the sheet's today) and the to-date (null for no end). */
public record ValidHold(LocalDate from, LocalDate to) {
}
