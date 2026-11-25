package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated retirement: the from-date, or null for the sheet's today. */
public record ValidRetire(LocalDate from) {
}
