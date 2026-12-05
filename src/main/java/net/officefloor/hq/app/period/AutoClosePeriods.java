package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;

/**
 * Once the sheet's new today is stored, closes each open period (a soft-closed one keeps its fixed figures) whose to-date plus the sheet's grace days is
 * before it (none when grace days are off), in order of their to-dates, exactly as a close by hand would, each
 * audited PERIOD_CLOSED with auto=yes; the sheet goes on.
 */
public class AutoClosePeriods {
    public Sheet close(@Parameter Sheet sheet, PeriodRepository repository, SettingsRepository settings, Rollup rollup,
            HttpServletRequest request, net.officefloor.hq.app.pool.PoolFreeze freeze, Audit audit) {
        Integer grace = settings.graceDays(sheet.id());
        if (grace == null) return sheet;
        LocalDate today = sheet.todayDate();
        var due = repository.list(sheet.id()).stream()
                .filter(p -> !p.closed() && p.to().plusDays(grace).isBefore(today))
                .sorted(Comparator.comparing(Period::to).thenComparing(Period::from).thenComparingLong(Period::id))
                .toList();
        for (Period period : due) {
            Map<Long, Long> personTotals = rollup.periodDueByPerson(period.sheetId(), period.from(), period.to());
        java.util.Map<Long, Long> personCarried =
                rollup.periodCarriedByPerson(period.sheetId(), period.from(), period.to());
            net.officefloor.hq.app.pool.FrozenPools pools = freeze.now(period.sheetId());
            repository.close(period.id(), personTotals, personCarried, pools);
            Period closed = period.closedWith(personTotals, personCarried, pools);
            audit.record(AuditLine.of("PERIOD_CLOSED", closed.sheetId(), AuditLine.user(request),
                    "period=" + closed.name(), "total=" + Claim.money(closed.closedTotalCents()), "auto=yes"));
        }
        return sheet;
    }
}
