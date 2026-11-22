package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A period on a sheet: a name unique on the sheet, from and to inclusive. */
public record Period(String sheetId, String name, LocalDate from, LocalDate to) {
}
