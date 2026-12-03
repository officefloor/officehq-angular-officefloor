package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A generate once validated: from on or before to. */
public record GenerateFields(LocalDate from, LocalDate to) {
}
