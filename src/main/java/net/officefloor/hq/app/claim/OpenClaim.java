package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to OPEN, refusing it when its status does not allow, gives it its number and records the
 * signed-in user as the one who opened it; the claim as it now is goes on. Refused too when its note is empty
 * and its due is above the sheet's note threshold in force on its date.
 */
public class OpenClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods, PersonRepository people, RateRepository rates,
            HttpServletRequest request) throws InvalidClaimStatusException {
        NoteCheck.check(claim, repository, people, rates, settings, sheets);
        return open(claim, repository, AuditLine.user(request), sheets, settings, periods);
    }

    /** Opens the claim for the user, numbering it; refused (nothing written) when its status does not allow. */
    static Claim open(Claim claim, ClaimRepository repository, String user, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods) throws InvalidClaimStatusException {
        if (!settings.allowed(claim.sheetId(), user, "open")) {
            throw new InvalidClaimStatusException("Your role may not open a claim.");
        }
        if (claim.status().canBecome(ClaimStatus.OPEN)) {
            checkCap(claim, repository, periods);
        }
        Claim opened = ClaimStatusChange.to(claim, ClaimStatus.OPEN, repository);
        repository.setOpenedBy(opened.id(), user);
        return opened.withNumber(number(opened, repository, sheets, settings, periods)).withOpenedBy(user);
    }

    /**
     * Refuses opening the claim when the period it belongs to (that of its due-by) has a cap and the claim's
     * person already has that many OPEN or PENDING claims in it.
     */
    static void checkCap(Claim claim, ClaimRepository repository, PeriodRepository periods)
            throws InvalidClaimStatusException {
        if (claim.dueBy() == null) return;
        Period period = periods.list(claim.sheetId()).stream().filter(p -> p.contains(claim.dueBy())).findFirst()
                .orElse(null);
        if (period == null || period.cap() == null) return;
        periods.lockSheet(claim.sheetId()); // one opening at a time counts against the cap
        long open = repository.list(claim.sheetId()).stream()
                .filter(c -> c.id() != claim.id() && c.personId() == claim.personId() && c.status().isOpen()
                        && c.dueBy() != null && period.contains(c.dueBy()))
                .count();
        if (open >= period.cap()) {
            throw new InvalidClaimStatusException("The person already has " + open + " open claim"
                    + (open == 1 ? "" : "s") + " in period " + period.name() + ", its cap.");
        }
    }

    /**
     * Numbers the claim just opened. While the sheet's period numbering is on (a from-date set) and its today
     * is on or after that date, the claim takes the next number within the period its due-by falls in
     * ({@code <period name>-<n>}), or X-{@code <n>} when it falls in none; otherwise the next number of the
     * tree's sequence for the fiscal year (by the sheet's fiscal start month) its due-by falls in, FY{@code <year>-<n>}.
     */
    static String number(Claim claim, ClaimRepository repository, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods) {
        String sheetId = claim.sheetId();
        LocalDate from = settings.periodNumberingFrom(sheetId);
        if (from == null || sheets.today(sheetId).isBefore(from)) {
            LocalDate placed = claim.dueBy() != null ? claim.dueBy() : claim.date();
            int startMonth = settings.fiscalStartMonth(sheetId);
            int fy = placed.getMonthValue() >= startMonth ? placed.getYear() : placed.getYear() - 1;
            return repository.assignNextFiscalNumber(sheetId, sheets.wholeTree(sheetId), claim.id(), fy);
        }
        Period period = periods.list(sheetId).stream().filter(p -> p.contains(claim.dueBy())).findFirst()
                .orElse(null);
        return period == null
                ? repository.assignNextNumberIn(sheetId, claim.id(), "X", "X")
                : repository.assignNextNumberIn(sheetId, claim.id(), "P" + period.id(), period.name());
    }
}
