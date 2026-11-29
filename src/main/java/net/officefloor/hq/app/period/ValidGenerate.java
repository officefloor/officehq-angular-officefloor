package net.officefloor.hq.app.period;

import java.time.YearMonth;

/** A checked generate of monthly periods: who asks, the sheet and the first and last months (inclusive). */
public record ValidGenerate(String user, String sheetId, YearMonth first, YearMonth last) {
}
