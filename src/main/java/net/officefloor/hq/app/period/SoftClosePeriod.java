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
 * Soft-close an open period, by the roles that may close it: its due-total and each person's figure for
 * it are fixed now, as on a close, but claims dated inside it can still be added and changed.
 */
public class SoftClosePeriod {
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
            throw new InvalidPeriodException("Your role (" + settings.roleOf(id, user) + ") may not soft-close a period on this sheet.");
        }
        if (current.fixed()) {
            throw new InvalidPeriodException("The period " + current.name() + " is already " + (current.closed() ? "closed" : "soft-closed") + ".");
        }
        PeriodResponse closed = PeriodClosing.fix(id, current, user, false, true, sheets, periods, people, claims, rates, settings, audit);
        period.set(closed);
    }
}
