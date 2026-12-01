package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.Locale;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * Gives a claim the next number of the sequence it is numbered in: the one its sheet shares with its tree, or, once per-period numbering is on
 * (the sheet's today on or after its from-date), the sequence of the period its due-by falls in ("X" when none).
 * Counters only go up, so a number given out is never given out again.
 */
public final class ClaimNumbering {
    private ClaimNumbering() {
    }

    public static String assignNext(String sheetId, long claimId, String dueBy, SheetRepository sheets,
            ClaimRepository claims, PeriodRepository periods, SettingsRepository settings) {
        LocalDate today = sheets.today(sheetId).orElse(null);
        LocalDate from = settings.periodNumberingFrom(sheetId).orElse(null);
        if (from != null && today != null && !today.isBefore(from)) {
            String period = periods.containing(sheetId, LocalDate.parse(dueBy));
            return period == null ? claims.assignPeriodNumber(sheetId, claimId, "x", "X")
                    : claims.assignPeriodNumber(sheetId, claimId, "p:" + period.toLowerCase(Locale.ROOT), period);
        }
        return claims.assignNumber(sheetId, claimId);
    }
}
