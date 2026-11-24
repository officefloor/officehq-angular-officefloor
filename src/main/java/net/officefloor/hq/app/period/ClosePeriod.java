package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetResponse;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Close the named period, fixing its due-total at what it is now (afresh for a soft-closed one); a period already closed is
 *  refused, as is a user whose role the permission matrix does not allow to close. */
public class ClosePeriod {

    public void close(@PathVariable("name") String name, @Val Sheet sheet, PeriodRepository periods,
            PersonRepository people, ClaimRepository claims, RateRepository rates, StatementRepository statements,
            Out<Period> periodOut, net.officefloor.hq.app.setting.SheetRoleRepository roles,
            jakarta.servlet.http.HttpServletRequest http) throws PeriodNotFoundException, InvalidPeriodException {
        periods.lockSheet(sheet.getId());
        var all = periods.findBySheetIdOrderByFromAsc(sheet.getId());
        Period period = all.stream().filter(p -> p.getName().equals(name.trim())).findFirst()
                .orElseThrow(() -> new PeriodNotFoundException("No such period on this sheet."));
        String role = roles.roleOf(sheet.getId(), net.officefloor.hq.app.Audit.user(http));
        if (!sheet.allows("close", role)) {
            throw new InvalidPeriodException("A " + role + " may not close a period on this sheet.");
        }
        if (period.isHardClosed()) {
            throw new InvalidPeriodException("The period " + period.getName() + " is already closed.");
        }
        closeNow(period, sheet, all, periods, people, claims, rates, statements);
        periodOut.set(period);
    }

    /** Close {@code period} (one of the sheet's periods {@code all}), fixing its due-total and each
     *  person's due-total and carried figure for it at what they are now, and save it. */
    static void closeNow(Period period, Sheet sheet, java.util.List<Period> all, PeriodRepository periods,
            PersonRepository people, ClaimRepository claims, RateRepository rates, StatementRepository statements) {
        fixNow(period, false, sheet, all, periods, people, claims, rates, statements);
    }

    /** As {@link #closeNow}, but soft-closing ({@code soft}) or closing the period. Its figures are
     *  worked out live (as if open) so a soft-closed period being closed fixes them afresh. */
    static void fixNow(Period period, boolean soft, Sheet sheet, java.util.List<Period> all, PeriodRepository periods,
            PersonRepository people, ClaimRepository claims, RateRepository rates, StatementRepository statements) {
        period.reopen();
        SheetResponse now = SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId()),
                claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()), rates.findInForce(sheet.getId()),
                statements.findBySheetIdOrderByIdAsc(sheet.getId()), all);
        BigDecimal total = now.periods().stream().filter(r -> r.name().equals(period.getName()))
                .map(r -> new BigDecimal(r.dueTotal())).findFirst().orElse(BigDecimal.ZERO.setScale(2));
        java.util.Map<Long, BigDecimal> personTotals = new java.util.HashMap<>();
        now.people().forEach(p -> personTotals.put(p.id(), p.periodTotals().stream()
                .filter(t -> t.period().equals(period.getName())).map(t -> new BigDecimal(t.dueTotal()))
                .findFirst().orElse(BigDecimal.ZERO.setScale(2))));
        java.util.Map<Long, BigDecimal> personCarried = new java.util.HashMap<>();
        now.people().forEach(p -> personCarried.put(p.id(), p.periodTotals().stream()
                .filter(t -> t.period().equals(period.getName())).map(t -> new BigDecimal(t.carried()))
                .findFirst().orElse(BigDecimal.ZERO.setScale(2))));
        java.util.Map<String, String> cuts = new java.util.HashMap<>();
        for (SheetResponse.PoolRow pool : now.pools()) {
            for (SheetResponse.PoolMemberRow m : pool.members()) {
                cuts.put(SheetResponse.cutKey(pool, m), m.cut());
            }
        }
        if (soft) {
            period.softClose(total, personTotals, personCarried);
        } else {
            period.close(total, personTotals, personCarried);
        }
        period.fixCuts(cuts);
        periods.save(period);
    }
}
