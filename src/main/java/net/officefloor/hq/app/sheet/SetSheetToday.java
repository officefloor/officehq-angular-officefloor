package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodCloser;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/today: change the sheet's today, close every open period lapsed past
 *  its grace days, snapshot each person's due-total on the day being left, release every claim editor's lock when the date changed, and return the sheet. */
public class SetSheetToday {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody SheetTodayRequest request,
            SheetStore store, Rollup rollup, SettingsStore roles, PeriodCloser closer, ClaimStore claims, Audit audit,
            net.officefloor.hq.app.snapshot.SnapshotStore snapshots,
            ObjectResponse<Sheet> response) throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String raw = request == null || request.date() == null ? "" : request.date().trim();
        if (id.isEmpty() || id.length() > 200) throw new InvalidSheetException("Enter a sheet id.");
        if (by.isEmpty()) throw new InvalidSheetException("Sign in first.");
        if (roles.viewer(id, by)) throw new InvalidSheetException(Role.VIEWER_REFUSED);
        if (roles.archived(id)) throw new InvalidSheetException(Role.ARCHIVED_REFUSED);
        String refusal = roles.refusal(id, by, "today", "change the sheet's today");
        if (refusal != null) throw new InvalidSheetException(refusal);
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a date as yyyy-mm-dd.");
        }
        Rollup.Snapshot before = rollup.snapshot(id);
        LocalDate was = claims.today(id);
        if (was == null) throw new InvalidSheetException("Load the sheet first.");
        // One SNAPSHOT per person, in list order, of the due-total on the day being left; written while
        // the sheet is still on that day, so a delegation covering it is carried (for=) on each line.
        // While the score log is on, one SCORE per person, in list order, of the score on the day being left.
        if (!date.equals(was) && roles.scoreLog(id))
            for (String[] s : rollup.scores(id).values())
                audit.change("SCORE", id, by, "name=" + s[0], "score=" + s[1]);
        if (!date.equals(was))
            for (java.util.Map.Entry<Long, Rollup.Figures> e : before.people().entrySet()) {
                Rollup.Figures f = e.getValue();
                audit.change("SNAPSHOT", id, by, "name=" + f.name(), "due-total=" + f.dueTotal());
                snapshots.add(id, e.getKey(), was, date, f.dueTotal(), by);
            }
        Sheet sheet = store.setToday(id, date);
        if (sheet == null) throw new InvalidSheetException("Load the sheet first.");
        // A changed today releases every claim editor's lock on the sheet.
        if (!date.equals(was)) claims.unlockAll(id);
        closer.closeLapsed(id, by, date);
        rollup.audit(id, by, before);
        response.send(sheet);
    }
}
