package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated change of a sheet's today. */
public record SheetToday(String sheetId, String user, LocalDate today) {
}
