package net.officefloor.hq.app.holiday;

import java.util.HashSet;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/**
 * Works out again the due-by of every claim on the sheet that is not SETTLED or VOID and is due by the new holiday
 * or later: from the claim's date, with the terms it was fixed with, over the holidays now on the sheet.
 * The holiday goes on.
 */
public class RefixDueBys {
    public Holiday refix(@Parameter Holiday holiday, HolidayRepository holidays, ClaimRepository claims) {
        claims.refixDueBys(holiday.sheetId(), holiday.date(), new HashSet<>(holidays.list(holiday.sheetId())));
        return holiday;
    }
}
