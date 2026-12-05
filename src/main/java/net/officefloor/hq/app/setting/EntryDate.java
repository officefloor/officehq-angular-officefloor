package net.officefloor.hq.app.setting;

import java.time.LocalDate;

/** The entry date once read and checked; null for blank (off: a new claim takes the sheet's today). */
public record EntryDate(LocalDate date) {
}
