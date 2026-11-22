package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A validated period to add to a sheet. */
public record PeriodChange(String sheetId, String user, String name, LocalDate from, LocalDate to, Integer cap) {
}
