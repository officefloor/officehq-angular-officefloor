package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Reopen a closed or soft-closed period of a sheet, making its due-total live again. Only a role the permission matrix
 * allows to reopen (by default a steward) may; anyone else,
 * an unknown period or one that is not closed is refused and nothing changes.
 */
public class ReopenPeriod {
    public void reopen(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String period = name == null ? "" : name.strip();
        store.ensure(id);
        Period now = store.periods(id).stream().filter(p -> p.name().equals(period)).findFirst().orElse(null);
        if (now == null) {
            throw new InvalidSheetException("No such period on this sheet.");
        }
        String by = user == null ? "" : user.strip();
        Permissions.check(id, "reopen", by, store, "Your role may not reopen a period.");
        if (now.locked()) {
            throw new InvalidSheetException("The period is locked.");
        }
        if (!now.fixed() || !store.reopenPeriod(id, period)) {
            throw new InvalidSheetException("The period is not closed.");
        }
        audit.record(AuditLines.line("PERIOD_REOPENED", id, user, "period=" + period));
        sheet.set(SheetResponse.of(id, store));
    }
}
