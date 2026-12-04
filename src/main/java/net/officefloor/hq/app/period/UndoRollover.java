package net.officefloor.hq.app.period;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/rollover/undo: undo the sheet's last rollover. Only the steward who made it,
 * only on the same sheet-today it was made, and only while no claim belongs (by its date or due-by) to a
 * period it generated. The periods it generated are removed and the opening amounts it set taken back;
 * ROLLOVER_UNDONE fy=FY&lt;old&gt; is audited. Anything refused writes nothing.
 */
public class UndoRollover {
    public void undo(@PathVariable("sheetId") String sheetId, PeriodStore store, ClaimStore claims,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<RolloverResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        store.lockSheet(sheet);
        PeriodStore.LastRollover last = store.lastRollover(sheet);
        if (last == null) {
            throw new InvalidSheetRequestException("There is no rollover to undo.");
        }
        if (!last.by().equals(by)) {
            throw new InvalidSheetRequestException("Only " + last.by() + ", who made the rollover, may undo it.");
        }
        if (!last.on().equals(claims.today(sheet))) {
            throw new InvalidSheetRequestException("A rollover can only be undone on the day it was made.");
        }
        List<Period> generated = new ArrayList<>();
        for (Period p : store.list(sheet)) {
            if (last.periods().contains(p.name())) {
                generated.add(p);
            }
        }
        for (Claim c : claims.list(sheet)) {
            for (Period p : generated) {
                if (within(c.date(), p) || within(c.dueBy(), p)) {
                    throw new InvalidSheetRequestException(
                            "A claim belongs to period " + p.name() + ": the rollover can no longer be undone.");
                }
            }
        }
        for (PeriodStore.RolloverOpening o : last.openings()) {
            store.takeBackOpening(sheet, o);
        }
        for (Period p : generated) {
            store.remove(sheet, p.name());
        }
        store.forgetRollover(sheet);
        audit.record("ROLLOVER_UNDONE sheet=" + sheet + " by=" + by + " fy=FY" + last.fy());
        response.send(new RolloverResult(generated.size(), generated));
    }

    private static boolean within(String date, Period p) {
        return date != null && p.from().compareTo(date) <= 0 && p.to().compareTo(date) >= 0;
    }
}
