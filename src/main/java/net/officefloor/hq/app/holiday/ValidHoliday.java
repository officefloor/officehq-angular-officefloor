package net.officefloor.hq.app.holiday;

import java.time.LocalDate;

/** A checked add of a holiday: who adds it, the sheet and the date. */
public record ValidHoliday(String user, String sheetId, LocalDate date) {
}
