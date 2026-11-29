package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A period on a sheet, as stored: its name and its from and to dates, both inclusive. */
public record Period(long id, String sheetId, String name, LocalDate from, LocalDate to) {
}
