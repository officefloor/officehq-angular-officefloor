package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to SETTLED, refusing it when its status does not allow, and fixes its due: the figure bound
 * at its person's last statement, else its live due at its person's grade's rate in force on its date, at least
 * the sheet's floor (none when the grade has no rate), with its late charge on the sheet's today frozen in; the
 * claim as it now is goes on.
 * A claim deferred past the sheet's today cannot be settled: that is refused and nothing changes.
 * The user who opened the claim, or who last edited it, may not settle it (four eyes): that is refused and
 * nothing changes.
 * A claim with no proofs whose due is above the proof threshold in force for it (its grade's on its date, else the sheet's) cannot be settled:
 * that is refused (before the clerk limit is considered) and nothing changes.
 * A clerk (any user the sheet does not make a steward) may settle only a claim whose due is at or below the
 * clerk limit in force for it (its person's grade's on the sheet's today when one is set, else the sheet's) (a due of n/a is within any limit; no limit allows any); above it the claim goes to
 * PENDING instead, with no due fixed, to await a steward's approval.
 * Settled as of a date (on or before the sheet's today; a later one is refused, as is a claim not on the sheet
 * then), the due fixed is the claim's due as it stood at the end of that date (see SettlingDueOn).
 */
public class SettleClaim {
    public Claim apply(@Val Claim claim, @Val SettleOn on, ClaimRepository repository, PersonRepository people,
            RateRepository rates, SettingsRepository settings, SheetRepository sheets,
            net.officefloor.hq.app.period.PeriodRepository periods,
            net.officefloor.hq.app.history.SheetHistory history, HttpServletRequest request)
            throws InvalidClaimStatusException {
        String user = AuditLine.user(request);
        if (on.date() == null) {
            return settle(claim, user, repository, people, rates, settings, sheets, periods);
        }
        Long due = check(claim, user, repository, people, rates, settings, sheets, on.date(), history);
        return fix(claim, user, due, repository, people, settings, sheets, periods);
    }

    /** Settles the claim as the user (or moves it to PENDING); refused (nothing written) when not allowed. */
    static Claim settle(Claim claim, String user, ClaimRepository repository, PersonRepository people,
            RateRepository rates, SettingsRepository settings, SheetRepository sheets,
            net.officefloor.hq.app.period.PeriodRepository periods)
            throws InvalidClaimStatusException {
        Long due = check(claim, user, repository, people, rates, settings, sheets);
        return fix(claim, user, due, repository, people, settings, sheets, periods);
    }

    /**
     * Settles the claim, already checked, as the user at the due given, or moves it to PENDING when the user is a
     * clerk and the due is above the clerk limit in force for it. A claim settled without a number takes the next
     * number of its sequence then (see {@link #numbered}).
     */
    static Claim fix(Claim claim, String user, Long due, ClaimRepository repository, PersonRepository people,
            SettingsRepository settings, SheetRepository sheets, net.officefloor.hq.app.period.PeriodRepository periods)
            throws InvalidClaimStatusException {
        if (claim.status().canBecome(ClaimStatus.SETTLED) && due != null
                && !"steward".equals(settings.role(claim.sheetId(), user))) {
            net.officefloor.hq.app.person.Person person = people.find(claim.sheetId(), claim.personId());
            java.time.LocalDate today = settings.sheetToday(claim.sheetId());
            String grade = person == null || today == null ? null : person.gradeOn(today);
            Long limit = settings.clerkLimitFor(claim.sheetId(), grade, claim.date());
            if (limit != null && due > limit) {
                return ClaimStatusChange.to(claim, ClaimStatus.PENDING, repository);
            }
        }
        Claim settled = ClaimStatusChange.to(claim, ClaimStatus.SETTLED, repository);
        repository.setSettledDue(claim.id(), due);
        return numbered(settled.withSettledDue(due), repository, sheets, settings, periods);
    }

    /**
     * A claim is numbered when it is settled or approved: one with no number yet takes the next number of its
     * sequence (as {@link OpenClaim#number} numbers, by the date that places it then); one already numbered keeps it.
     */
    static Claim numbered(Claim claim, ClaimRepository repository, SheetRepository sheets,
            SettingsRepository settings, net.officefloor.hq.app.period.PeriodRepository periods) {
        if (claim.number() != null) return claim;
        return claim.withNumber(OpenClaim.number(claim, repository, sheets, settings, periods));
    }

    /**
     * Refuses (writing nothing) whatever settling the claim as the user would refuse; otherwise the due it would
     * be fixed at (null when none). Going to PENDING is not a refusal.
     */
    static Long check(Claim claim, String user, ClaimRepository repository, PersonRepository people,
            RateRepository rates, SettingsRepository settings, SheetRepository sheets)
            throws InvalidClaimStatusException {
        return check(claim, user, repository, people, rates, settings, sheets, null, null);
    }

    /** As {@link #check}, settling as of the date given (null: now) with the due as it stood at its end. */
    static Long check(Claim claim, String user, ClaimRepository repository, PersonRepository people,
            RateRepository rates, SettingsRepository settings, SheetRepository sheets, java.time.LocalDate on,
            net.officefloor.hq.app.history.SheetHistory history)
            throws InvalidClaimStatusException {
        if (!settings.allowed(claim.sheetId(), user, "settle")) {
            throw new InvalidClaimStatusException("Your role may not settle a claim.");
        }
        if (claim.status() == ClaimStatus.OPEN && claim.openedBy() != null
                && claim.openedBy().equals(user)) {
            throw new InvalidClaimStatusException("The user who opened a claim cannot settle it.");
        }
        if (claim.status() == ClaimStatus.OPEN && user.equals(repository.editedBy(claim.id()))) {
            throw new InvalidClaimStatusException("The user who last edited a claim cannot settle it.");
        }
        if (claim.deferredOn(sheets.today(claim.sheetId()))) {
            throw new InvalidClaimStatusException("The claim is deferred until " + claim.deferredUntil()
                    + " and cannot be settled before then.");
        }
        Long due = on != null ? SettlingDueOn.of(claim, on, sheets, history) : SettlingDue.of(claim, repository, people, rates, settings, sheets);
        if (claim.status() == ClaimStatus.OPEN) {
            ProofCheck.check(claim, due, settings, people, repository, "settled");
        }
        if (!claim.status().canBecome(ClaimStatus.SETTLED)) {
            throw new InvalidClaimStatusException(
                    "A " + claim.status() + " claim cannot become " + ClaimStatus.SETTLED + ".");
        }
        return due;
    }
}
