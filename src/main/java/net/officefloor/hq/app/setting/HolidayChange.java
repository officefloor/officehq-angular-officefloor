package net.officefloor.hq.app.setting;

import java.time.LocalDate;

/** A validated holiday to add to a sheet by a user. */
public record HolidayChange(String sheetId, String user, LocalDate date) {
}
