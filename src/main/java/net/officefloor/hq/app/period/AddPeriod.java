package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/periods: add a period, audit it and answer with it. */
public class AddPeriod {
    public void add(@PathVariable("sheetId") String sheetId, @Val PeriodFields fields, PeriodStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Period> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Period added = store.add(sheet, fields);
        audit.record("PERIOD_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " period=" + added.name()
                + " from=" + added.from() + " to=" + added.to()
                + (added.cap() != null ? " cap=" + added.cap() : ""));
        response.send(added);
    }
}
