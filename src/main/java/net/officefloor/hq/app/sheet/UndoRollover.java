package net.officefloor.hq.app.sheet;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward undoes the last rollover on the sheet, on the same sheet-today it was made: the periods it generated are
 * removed and the opening balances it set are taken back, and ROLLOVER_UNDONE fy=&lt;old FY&gt; is written. Refused,
 * changing nothing, when the user is not a steward, there is no rollover to undo (none, or the last already undone),
 * it was made by someone else or on another day, or a claim now belongs to a period it generated.
 */
public class UndoRollover {
    public void undo(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<SheetResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String by = user == null ? "" : user.trim();
        if (by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can undo a rollover.");
        }
        store.ensure(id);
        synchronized (store) {
            SheetStore.RolloverLog last = store.lastRollover(id);
            if (last == null || last.undone()) {
                throw new InvalidSheetException("There is no rollover to undo.");
            }
            if (!by.equals(last.by())) {
                throw new InvalidSheetException("Only the steward who made the rollover can undo it.");
            }
            if (!last.on().equals(store.today(id))) {
                throw new InvalidSheetException("Only a rollover made today can be undone.");
            }
            List<Period> made = store.periods(id).stream().filter(p -> last.periods().contains(p.name())).toList();
            if (store.claimInPeriods(id, made)) {
                throw new InvalidSheetException("A claim belongs to a period the rollover made, so it cannot be undone.");
            }
            store.undoRollover(id, last);
            audit.record(AuditLines.line("ROLLOVER_UNDONE", id, user, "fy=" + last.fy()));
            response.send(SheetResponse.of(id, store));
        }
    }
}
