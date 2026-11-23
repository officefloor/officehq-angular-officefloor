package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** The dates to generate monthly periods between; a null date was left blank (the sheet's today for
 *  the from-date, the from-date for the to-date). */
public record GeneratePeriodsInput(LocalDate from, LocalDate to) {
}
