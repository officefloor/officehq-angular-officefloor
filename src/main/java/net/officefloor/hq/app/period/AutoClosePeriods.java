package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * Once the sheet's today has changed: while grace days are set, every open period whose to-date plus
 * the grace days is before the new today is closed (a soft-closed one, its figures already fixed, is left as it is), in order of their to-dates, exactly as a close by
 * hand would, each audited with auto=yes.
 */
public final class AutoClosePeriods {
    private AutoClosePeriods() {
    }

    public static void closeDue(String id, LocalDate today, String user, SheetRepository sheets, PeriodRepository periods,
            PersonRepository people, ClaimRepository claims, RateRepository rates, SettingsRepository settings,
            Audit audit) {
        Integer grace = settings.graceDays(id).orElse(null);
        if (grace == null) {
            return;
        }
        List<PeriodResponse> due = periods.list(id).stream()
                .filter(p -> !p.fixed() && LocalDate.parse(p.to()).plusDays(grace).isBefore(today))
                .sorted(Comparator.comparing(PeriodResponse::to)).toList();
        for (PeriodResponse p : due) {
            PeriodResponse current = periods.lockByName(id, p.name()).orElse(null);
            if (current == null || current.fixed()) {
                continue;
            }
            PeriodClosing.fix(id, current, user, true, sheets, periods, people, claims, rates, settings, audit);
        }
    }
}
