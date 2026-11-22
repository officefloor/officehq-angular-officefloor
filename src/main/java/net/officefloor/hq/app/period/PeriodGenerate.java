package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A validated request to generate one period per calendar month from the from-date's month to the to-date's month. */
public record PeriodGenerate(String sheetId, String user, LocalDate from, LocalDate to) {
}
