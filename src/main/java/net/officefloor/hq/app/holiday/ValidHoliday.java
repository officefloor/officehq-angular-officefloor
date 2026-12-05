package net.officefloor.hq.app.holiday;

import java.time.LocalDate;

/** A holiday request that has been read and checked. */
public record ValidHoliday(LocalDate date) {
}
