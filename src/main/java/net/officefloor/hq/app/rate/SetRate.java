package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** PUT /api/sheets/{sheetId}/rates: set a grade's rate (from a date, if given), audit it and answer with it. */
public class SetRate {
    public void set(@PathVariable("sheetId") String sheetId, @Val RateFields fields, RateStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Rate> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Rate saved = store.set(sheet, fields);
        audit.record("RATE_SET sheet=" + sheet + " by=" + SignedInUser.name(user) + " grade=" + saved.grade()
                + " rate=" + saved.rate() + (saved.from() == null ? "" : " from=" + saved.from())
                + (saved.to() == null ? "" : " to=" + saved.to()));
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(saved);
    }
}
