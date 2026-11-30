package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.List;

/**
 * A checked rollover: the sheet, who asks, the old fiscal year's name (FY<yyyy>), its periods on the sheet (in
 * date order, at least one) and the first and last days of the new fiscal year.
 */
public record ValidRollover(String sheetId, String user, String fy, List<Period> oldPeriods, LocalDate newFrom,
        LocalDate newTo) {
}
