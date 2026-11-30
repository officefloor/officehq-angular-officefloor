package net.officefloor.hq.app.rate;

import java.time.LocalDate;

/** A checked withdrawal of a rate: who withdraws it, the sheet, the grade and the from-date (null for the beginning of time). */
public record ValidRateWithdraw(String user, String sheetId, String grade, LocalDate from) {
}
