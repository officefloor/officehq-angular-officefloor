package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A generate request once its dates are read; a null date was left blank (the sheet's today). */
public record ValidGeneratePeriods(LocalDate from, LocalDate to) {
}
