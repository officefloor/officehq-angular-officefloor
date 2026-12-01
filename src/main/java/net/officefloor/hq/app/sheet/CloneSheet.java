package net.officefloor.hq.app.sheet;

import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimNumbering;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Clone the sheet to another id (a steward only; the other sheet must never have been used). The clone takes this
 * sheet's today, settings, roles, rates, holidays, void reasons, templates, people, pools, periods (all open) and
 * claims; statements are not copied. Each claim that had a number is numbered afresh by the clone's own numbering,
 * in the order the originals were opened. This sheet writes SHEET_CLONE_MADE; the clone writes SHEET_CLONED, then a
 * rollup line for every person and its totals.
 */
public class CloneSheet {
    public void cloneSheet(@PathVariable("sheetId") String sheetId, @Val SheetCloneRequest request,
            SheetRepository sheets, SheetCloner cloner, ClaimRepository claims, PeriodRepository periods,
            SettingsRepository settings, net.officefloor.hq.app.rate.RateRepository rates, Audit audit, Rollup rollup, Out<SheetCloneResponse> cloned)
            throws SheetNotFoundException, InvalidCloneException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        String user = request.user();
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, user))) {
            throw new InvalidCloneException("Only a steward can clone the sheet.");
        }
        String to = request.toSheet();
        if (to.equals(id) || sheets.today(to).isPresent()) {
            throw new InvalidCloneException("The sheet " + to + " is already in use: a clone needs an empty sheet.");
        }
        if (!cloner.copy(id, to, user)) {
            throw new InvalidCloneException("The sheet " + to + " is already in use: a clone needs an empty sheet.");
        }
        rates.setSource(to, id); // its rates fall back to this sheet's
        Map<String, String> numbers = new LinkedHashMap<>();
        for (SheetCloner.Numbered c : cloner.numberedInOpenOrder(to)) {
            numbers.put(c.number(), ClaimNumbering.assignNext(to, c.id(), c.dueBy(), sheets, claims, periods, settings));
        }
        cloner.renumberLinks(to, numbers);

        audit.change("SHEET_CLONE_MADE", id, user, "to=" + to);
        audit.change("SHEET_CLONED", to, user, "from=" + id);
        rollup.recordAll(to, user);
        cloned.set(new SheetCloneResponse(id, to));
    }
}
