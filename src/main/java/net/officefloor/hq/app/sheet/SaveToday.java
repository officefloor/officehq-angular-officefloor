package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/today: store the sheet's new today, audit the figures it moved (no line of
 * its own) and answer with the sheet.
 */
public class SaveToday {
    public void save(@PathVariable("sheetId") String sheetId, @Val LocalDate today, SheetStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Rollup rollup,
            ObjectResponse<SheetResponse> response) throws InvalidSheetRequestException {
        String id = SheetIds.check(sheetId);
        Rollup.Snapshot before = rollup.snapshot(id);
        store.setToday(id, today);
        rollup.report(id, SignedInUser.name(user), before);
        response.send(new SheetResponse(id, store.today(id).toString()));
    }
}
