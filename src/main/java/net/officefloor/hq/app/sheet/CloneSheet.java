package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/clone: a steward clones the sheet to a sheet id never used (see
 *  {@link SheetCloner}). The copied claims that had a number are numbered afresh by the clone's own
 *  numbering, in the order they were opened. The clone's first audit line is SHEET_CLONED, then its
 *  rollup lines for every person and its totals. */
public class CloneSheet {
    public void cloneSheet(@PathVariable("sheetId") String sheetId, @RequestBody CloneRequest request,
            SheetStore sheets, SheetCloner cloner, SettingsStore roles, ClaimStore claims, PeriodStore periods,
            Rollup rollup, Audit audit, ObjectResponse<Cloned> response) throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String to = request == null || request.to() == null ? "" : request.to().trim();
        if (id.isEmpty() || id.length() > 200) throw new InvalidSheetException("Enter a sheet id.");
        if (by.isEmpty()) throw new InvalidSheetException("Sign in first.");
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        if (!Role.STEWARD.equals(roles.role(id, by)))
            throw new InvalidSheetException("Only a steward can clone the sheet.");
        if (to.isEmpty() || to.length() > 200) throw new InvalidSheetException("Enter the id of the sheet to clone to.");
        if (sheets.today(to) != null) throw new InvalidSheetException("That sheet has been used; clone to a new sheet id.");

        Rollup.Snapshot before = new Rollup.Snapshot(Map.of(), null, null, null);
        List<SheetCloner.ToNumber> toNumber = cloner.copy(id, to, by);
        boolean byPeriod = roles.periodNumberingOn(to);
        Map<String, String> numbers = new HashMap<>();
        for (SheetCloner.ToNumber n : toNumber) {
            String sequence = null;
            if (byPeriod) {
                Claim c = claims.find(to, n.id());
                String period = periods.nameOn(to, LocalDate.parse(c.dueBy()));
                sequence = period == null ? "" : period;
            }
            numbers.put(n.oldNumber(), claims.number(to, n.id(), sequence));
        }
        cloner.renumberLinks(to, numbers);

        audit.change("SHEET_CLONE_MADE", id, by, "to=" + to);
        audit.change("SHEET_CLONED", to, by, "from=" + id);
        rollup.audit(to, by, before);
        response.send(new Cloned(id, to));
    }
}
