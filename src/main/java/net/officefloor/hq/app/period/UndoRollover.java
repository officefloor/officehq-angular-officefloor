package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Undoes the sheet's last rollover: only by the steward who made it, on the same sheet-today, while it has not been
 * undone and no claim (whatever its status) falls in a period it generated. Removes the periods it generated and the
 * opening balances it set, then audits ROLLOVER_UNDONE fy=FY&lt;old year&gt;. Anything else is refused, writing
 * nothing.
 */
public class UndoRollover {
    public List<Period> undo(@Val Sheet sheet, SettingsRepository settings, RolloverRepository rollovers,
            PeriodRepository periods, ClaimRepository claims, HttpServletRequest http, Audit audit)
            throws InvalidPeriodException {
        String user = AuditLine.user(http);
        if (!"steward".equals(settings.role(sheet.id(), user))) {
            throw new InvalidPeriodException("Only a steward may undo a rollover.");
        }
        periods.lockSheet(sheet.id());
        RolloverRepository.Rollover last = rollovers.last(sheet.id());
        if (last == null || last.undone()) {
            throw new InvalidPeriodException("There is no rollover to undo.");
        }
        if (!last.user().equals(user)) {
            throw new InvalidPeriodException("Only the steward who made the rollover may undo it.");
        }
        if (!last.madeOn().equals(sheet.todayDate())) {
            throw new InvalidPeriodException("A rollover can only be undone on the day it was made.");
        }
        List<Period> made = periods.list(sheet.id()).stream().filter(p -> last.periodIds().contains(p.id())).toList();
        boolean used = claims.list(sheet.id()).stream()
                .anyMatch(c -> c.date() != null && made.stream().anyMatch(p -> p.contains(c.date())));
        if (used) {
            throw new InvalidPeriodException("A claim now belongs to a period the rollover generated.");
        }
        rollovers.undo(sheet.id(), last);
        audit.record(AuditLine.of("ROLLOVER_UNDONE", sheet.id(), user, "fy=FY" + last.fy()));
        return made;
    }
}
