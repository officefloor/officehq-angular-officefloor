package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A period once validated: a non-blank name and from on or before to. */
public record PeriodFields(String name, LocalDate from, LocalDate to) {
}
