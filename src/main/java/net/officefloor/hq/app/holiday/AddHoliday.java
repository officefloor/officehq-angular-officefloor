package net.officefloor.hq.app.holiday;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/holidays: add a holiday, audit it and answer with it. */
public class AddHoliday {
    public void add(@PathVariable("sheetId") String sheetId, @Val LocalDate date, HolidayStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Holiday> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Holiday added = store.add(sheet, date);
        audit.record("HOLIDAY_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " date=" + added.date());
        response.send(added);
    }
}
