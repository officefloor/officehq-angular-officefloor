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
 * Moves the claim to OPEN, refusing it when its status does not allow, and records the
 * signed-in user as the one who opened it; the claim as it now is goes on. Refused too when its note is empty
 * and its due is above the sheet's note threshold in force on its date, and for a user who is not a steward while the
 * claim's person is flagged.
 */
public class OpenClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods, PersonRepository people, RateRepository rates,
            HttpServletRequest request) throws InvalidClaimStatusException {
        NoteCheck.check(claim, repository, people, rates, settings, sheets);
        return openOrReview(claim, repository, AuditLine.user(request), sheets, settings, periods, people, rates);
    }

    /**
     * Opens the claim for the user as {@link #open} does, except that a DRAFT whose due is above the sheet's
     * review threshold in force on its date goes to REVIEW instead: no number yet, the user recorded as the one
     * who opened it. Refused (nothing written) as opening it would be.
     */
    static Claim openOrReview(Claim claim, ClaimRepository repository, String user, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods, PersonRepository people, RateRepository rates)
            throws InvalidClaimStatusException {
        checkFlag(claim, user, sheets, settings, people);
        if (claim.status().canBecome(ClaimStatus.REVIEW)) {
            Long threshold = settings.reviewThreshold(claim.sheetId(), claim.date());
            Long due = threshold == null ? null : SettlingDue.of(claim, repository, people, rates, settings, sheets);
            if (due != null && due > threshold) {
                if (!settings.allowed(claim.sheetId(), user, "open")) {
                    throw new InvalidClaimStatusException("Your role may not open a claim.");
                }
                checkCap(claim, repository, periods);
                checkMaxOpen(claim, repository, settings, periods);
                Claim review = ClaimStatusChange.to(claim, ClaimStatus.REVIEW, repository);
                repository.setOpenedBy(review.id(), user);
                return review.withOpenedBy(user);
            }
        }
        return open(claim, repository, user, sheets, settings, periods);
    }

    /**
     * A steward's review of a REVIEW claim: it becomes OPEN (still with no number); who opened it stays as it was.
     * Refused (nothing written) when the claim is not REVIEW or the user is not a steward.
     */
    static Claim review(Claim claim, ClaimRepository repository, String user, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods) throws InvalidClaimStatusException {
        if (claim.status() != ClaimStatus.REVIEW) {
            throw new InvalidClaimStatusException("Only a REVIEW claim can be reviewed; this one is " + claim.status() + ".");
        }
        if (!"steward".equals(settings.role(claim.sheetId(), user))) {
            throw new InvalidClaimStatusException("Only a steward can review a claim.");
        }
        checkCap(claim, repository, periods);
        checkMaxOpen(claim, repository, settings, periods);
        if (!repository.changeStatus(claim.id(), ClaimStatus.REVIEW, ClaimStatus.OPEN)) {
            throw new InvalidClaimStatusException("Only a REVIEW claim can be reviewed.");
        }
        return claim.withStatus(ClaimStatus.OPEN);
    }

    /** Opens the claim for the user (a claim is numbered only when settled or approved); refused (nothing written) when its status does not allow. */
    static Claim open(Claim claim, ClaimRepository repository, String user, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods) throws InvalidClaimStatusException {
        return open(claim, repository, user, sheets, settings, periods, true);
    }

    /**
     * Opens the claim as {@link #open(Claim, ClaimRepository, String, SheetRepository, SettingsRepository, PeriodRepository)}
     * does; without {@code countsAgainstMax} (the part split off an OPEN claim) the sheet's maximum of open claims per
     * person is not checked.
     */
    static Claim open(Claim claim, ClaimRepository repository, String user, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods, boolean countsAgainstMax)
            throws InvalidClaimStatusException {
        if (!settings.allowed(claim.sheetId(), user, "open")) {
            throw new InvalidClaimStatusException("Your role may not open a claim.");
        }
        if (claim.status().canBecome(ClaimStatus.OPEN)) {
            checkCap(claim, repository, periods);
            if (countsAgainstMax) checkMaxOpen(claim, repository, settings, periods);
        }
        Claim opened = ClaimStatusChange.to(claim, ClaimStatus.OPEN, repository);
        repository.setOpenedBy(opened.id(), user);
        return opened.withOpenedBy(user);
    }

    /**
     * Refuses opening the claim for a user who is not a steward while its person is flagged: the sheet's today on
     * or before the flag's until-date.
     */
    static void checkFlag(Claim claim, String user, SheetRepository sheets, SettingsRepository settings,
            PersonRepository people) throws InvalidClaimStatusException {
        net.officefloor.hq.app.person.PersonFlag flag = people.flag(claim.personId());
        if (flag == null || !flag.inForceOn(sheets.today(claim.sheetId()))) return;
        if (!"steward".equals(settings.role(claim.sheetId(), user))) {
            throw new InvalidClaimStatusException("The person is flagged (" + flag.reason() + "): only a steward can open their claim.");
        }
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
     * Refuses opening the claim when the sheet has a maximum of open claims per person and the claim's person
     * already has that many OPEN or PENDING claims.
     */
    static void checkMaxOpen(Claim claim, ClaimRepository repository, SettingsRepository settings,
            PeriodRepository periods) throws InvalidClaimStatusException {
        Integer max = settings.maxOpen(claim.sheetId());
        if (max == null) return;
        periods.lockSheet(claim.sheetId()); // one opening at a time counts against the maximum
        long open = repository.list(claim.sheetId()).stream()
                .filter(c -> c.id() != claim.id() && c.personId() == claim.personId() && c.status().isOpen())
                .count();
        if (open >= max) {
            throw new InvalidClaimStatusException("The person already has " + open + " open claim"
                    + (open == 1 ? "" : "s") + ", the sheet's maximum.");
        }
    }

    /**
     * Numbers the claim just settled or approved. While the sheet's period numbering is on (a from-date set) and its today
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
