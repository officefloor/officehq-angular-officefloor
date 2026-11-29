package net.officefloor.hq.app.holiday;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Stores the new holiday, then re-fixes the due-by of every claim not SETTLED or VOID whose due-by is on
 * or after it, from the claim's date with the terms it was fixed with, over the holidays now on the sheet.
 */
public class SaveHoliday {
    public void save(@Val ValidHoliday holiday, HolidayRepository repository, ClaimRepository claims) {
        repository.add(holiday.sheetId(), holiday.date(), holiday.user());
        claims.refixDueBys(holiday.sheetId(), holiday.date());
    }
}
