package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/clone: a steward clones the sheet to another, never used, id (see
 * {@link SheetCloner}). This sheet audits SHEET_CLONE_MADE to=; the clone SHEET_CLONED from=, then a ROLLUP
 * line for every person and its TOTALS. Answers with the clone. Refused, writing nothing, for anyone but a
 * steward or a sheet id already used.
 */
public class CloneSheet {
    public void cloneSheet(@PathVariable("sheetId") String sheetId, @RequestBody(required = false) CloneRequest request,
            SheetStore sheets, SettingsStore settings, SheetCloner cloner, Rollup rollup,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<SheetResponse> response) throws InvalidSheetRequestException {
        String id = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(id, by))) {
            throw new InvalidSheetRequestException("Only a steward can clone the sheet.");
        }
        String raw = request == null || request.to() == null ? "" : request.to().trim();
        if (raw.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the sheet id to clone to.");
        }
        String to = SheetIds.check(raw);
        if (to.equals(id) || sheets.exists(to)) {
            throw new InvalidSheetRequestException("The sheet " + to + " is already in use: clone to an empty sheet.");
        }
        cloner.cloneTo(id, to);
        audit.record("SHEET_CLONE_MADE sheet=" + id + " by=" + by + " to=" + to);
        audit.record("SHEET_CLONED sheet=" + to + " by=" + by + " from=" + id);
        Rollup.Snapshot now = rollup.snapshot(to);
        String head = " sheet=" + to + " by=" + by;
        for (Rollup.Figures f : now.people().values()) {
            audit.record("ROLLUP" + head + " person=" + f.name() + " claimed=" + f.claimed() + " due-total="
                    + f.dueTotal() + " overdue-total=" + f.overdueTotal());
        }
        audit.record("TOTALS" + head + " claimed-total=" + now.claimedTotal() + " due-total=" + now.dueTotal()
                + " overdue-total=" + now.overdueTotal());
        rollup.alerts(to, head, null, now);
        response.send(SheetResponse.of(to, sheets));
    }
}
