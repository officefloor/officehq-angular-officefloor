package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Reopen a closed period, by the roles the permission matrix allows (a steward unless set): its due-total is live again (the claims in it show
 * and total their current figures, bound ones at their bound figure).
 */
public class ReopenPeriod {
    public void reopen(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @Val PeriodCloseRequest request, SheetRepository sheets, PeriodRepository periods,
            SettingsRepository settings, Audit audit, Out<PeriodResponse> period)
            throws SheetNotFoundException, InvalidPeriodException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        String user = request.user().trim();
        PeriodResponse current = periods.lockByName(id, name)
                .orElseThrow(() -> new InvalidPeriodException("There is no period named " + name.trim() + "."));
        if (!settings.allowed(id, "reopen", user)) {
            throw new InvalidPeriodException("Your role (" + settings.roleOf(id, user) + ") may not reopen a period on this sheet.");
        }
        if (current.locked()) {
            throw new InvalidPeriodException("The period " + current.name() + " is locked; unlock it before reopening it.");
        }
        if (!current.fixed()) {
            throw new InvalidPeriodException("The period " + current.name() + " is not closed.");
        }
        periods.reopen(id, current.name());
        audit.change("PERIOD_REOPENED", id, user, "period=" + current.name());
        period.set(new PeriodResponse(current.name(), current.from(), current.to(), false, null, java.util.Map.of(), false, current.cap(),
                java.util.Map.of(), periods.list(id).stream().filter(p -> p.name().equals(current.name()))
                        .map(PeriodResponse::personOpening).findFirst().orElse(java.util.Map.of())));
    }
}
