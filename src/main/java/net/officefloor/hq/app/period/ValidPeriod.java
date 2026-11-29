package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A checked add of a period: who adds it, the sheet, the name and its inclusive from and to dates and its cap
 * on open claims per person (null for none). */
public record ValidPeriod(String user, String sheetId, String name, LocalDate from, LocalDate to, Integer cap) {
}
