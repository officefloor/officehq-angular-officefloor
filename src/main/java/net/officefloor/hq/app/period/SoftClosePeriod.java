package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Soft-close the named period: its due-total and each person's figure for it are fixed at what they
 *  are now, but claims dated in it can still be changed. A period already closed or soft-closed is
 *  refused, as is a user whose role the permission matrix does not allow to close. */
public class SoftClosePeriod {

    public void softClose(@PathVariable("name") String name, @Val Sheet sheet, PeriodRepository periods,
            PersonRepository people, ClaimRepository claims, RateRepository rates, StatementRepository statements,
            Out<Period> periodOut, SheetRoleRepository roles, HttpServletRequest http)
            throws PeriodNotFoundException, InvalidPeriodException {
        periods.lockSheet(sheet.getId());
        var all = periods.findBySheetIdOrderByFromAsc(sheet.getId());
        Period period = all.stream().filter(p -> p.getName().equals(name.trim())).findFirst()
                .orElseThrow(() -> new PeriodNotFoundException("No such period on this sheet."));
        String role = roles.roleOf(sheet.getId(), Audit.user(http));
        if (!sheet.allows("close", role)) {
            throw new InvalidPeriodException("A " + role + " may not close a period on this sheet.");
        }
        if (period.isSoftClosed()) {
            throw new InvalidPeriodException("The period " + period.getName() + " is already soft-closed.");
        }
        if (period.isClosed()) {
            throw new InvalidPeriodException("The period " + period.getName() + " is already closed.");
        }
        ClosePeriod.fixNow(period, true, sheet, all, periods, people, claims, rates, statements);
        periodOut.set(period);
    }
}
