package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.GradeFrom;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Dues;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Close a period: its due-total — the figures (as shown now) of the claims that count by the live rules
 * at the status they had at the end of the period's last day (not an unbound open claim dated within a
 * hold of its person) whose date falls in it, at
 * each person's grade, skipping the ones that are n/a — is fixed now.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @Val PeriodCloseRequest request, SheetRepository sheets, PeriodRepository periods,
            PersonRepository people, ClaimRepository claims, RateRepository rates, SettingsRepository settings, Audit audit,
            Out<PeriodResponse> period) throws SheetNotFoundException, InvalidPeriodException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        PeriodResponse current = periods.lockByName(id, name)
                .orElseThrow(() -> new InvalidPeriodException("There is no period named " + name.trim() + "."));
        String user = request.user().trim();
        if (!settings.allowed(id, "close", user)) {
            throw new InvalidPeriodException("Your role (" + settings.roleOf(id, user) + ") may not close a period on this sheet.");
        }
        if (current.closed()) {
            throw new InvalidPeriodException("The period " + current.name() + " is already closed.");
        }
        PeriodResponse closed = PeriodClosing.fix(id, current, user, false, sheets, periods, people, claims, rates, settings, audit);
        period.set(closed);
    }
}
