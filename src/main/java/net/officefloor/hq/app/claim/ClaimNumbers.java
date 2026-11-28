package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;

/** How a sheet numbers the claims settled on it (or arriving on it already numbered). */
public final class ClaimNumbers {
    private ClaimNumbers() {
    }

    /**
     * The number a claim numbered now on the sheet receives: with period numbering on (a from-date set and
     * the sheet's today on or after it) the next in its period's sequence (the period containing its
     * due-by: <period>-<n>, or X-<n> in no period), else the next in the
     * sheet-wide sequence of the fiscal year its due-by falls in (FY&lt;yyyy&gt;-&lt;n&gt;, shared across the tree).
     */
    public static String numberFor(String id, ClaimResponse claim, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings) {
        java.time.LocalDate from = settings.periodNumberingFrom(id);
        java.time.LocalDate today = claims.today(id);
        if (from != null && today != null && !today.isBefore(from))
            return claims.nextPeriodNumber(id, periods.containing(id, ClaimRepository.dueByOf(claim)));
        java.time.LocalDate dueBy = ClaimRepository.dueByOf(claim);
        return claims.nextFiscalNumber(id, ClaimRepository.fiscalYearOf(dueBy, settings.fiscalStartMonth(id)));
    }
}
