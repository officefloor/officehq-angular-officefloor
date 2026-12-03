package net.officefloor.hq.app.holiday;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/holidays: add a holiday, re-fix the due-by of every claim not SETTLED or VOID
 * due on or after it, audit it (then the figures that moved) and answer with it.
 */
public class AddHoliday {
    public void add(@PathVariable("sheetId") String sheetId, @Val LocalDate date, HolidayStore store,
            ClaimStore claims, Rollup rollup,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Holiday> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Holiday added = store.add(sheet, date);
        claims.refixDueBys(sheet, date);
        String by = SignedInUser.name(user);
        audit.record("HOLIDAY_ADDED sheet=" + sheet + " by=" + by + " date=" + added.date());
        rollup.report(sheet, by, before);
        response.send(added);
    }
}
