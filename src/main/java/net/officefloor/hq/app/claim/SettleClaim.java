package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to SETTLED, refusing it when its status does not allow, and fixes its due: the figure bound
 * at its person's last statement, else its live due at its person's grade's rate in force on its date, at least
 * the sheet's floor (none when the grade has no rate), with its late charge on the sheet's today frozen in; the
 * claim as it now is goes on.
 * The user who opened the claim may not settle it (four eyes): that is refused and nothing changes.
 * A clerk (any user the sheet does not make a steward) may settle only a claim whose due is at or below the
 * sheet's clerk limit (a due of n/a is within any limit; no limit allows any); above it that is refused.
 */
public class SettleClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, PersonRepository people,
            RateRepository rates, SettingsRepository settings, SheetRepository sheets, HttpServletRequest request)
            throws InvalidClaimStatusException, OverClerkLimitException {
        if (claim.status() == ClaimStatus.OPEN && claim.openedBy() != null
                && claim.openedBy().equals(AuditLine.user(request))) {
            throw new InvalidClaimStatusException("The user who opened a claim cannot settle it.");
        }
        Person person = people.find(claim.sheetId(), claim.personId());
        java.time.LocalDate today = sheets.today(claim.sheetId());
        boolean halfUp = claim.roundsHalfUp(repository.list(claim.sheetId()), settings.policyDate(claim.sheetId(), today));
        Long live = person == null ? null : Rate.inForce(rates.list(claim.sheetId()), person.gradeOn(claim.date()), claim.date())
                .map(r -> Claim.liveDueCents(claim.amountCents(), r.basisPoints(), settings.floor(claim.sheetId()), halfUp))
                .orElse(null);
        Long due = claim.dueWithCharge(claim.stated() ? claim.statedDueCents() : live,
                settings.terms(claim.sheetId()), today, settings.latePct(claim.sheetId()), halfUp);
        if (claim.status().canBecome(ClaimStatus.SETTLED) && due != null
                && !"steward".equals(settings.role(claim.sheetId(), AuditLine.user(request)))) {
            Long limit = settings.clerkLimit(claim.sheetId());
            if (limit != null && due > limit) {
                throw new OverClerkLimitException("A clerk can settle a claim only when its due is at or below the clerk limit ("
                        + SettingsRepository.money(limit) + ").");
            }
        }
        Claim settled = ClaimStatusChange.to(claim, ClaimStatus.SETTLED, repository);
        repository.setSettledDue(claim.id(), due);
        return settled.withSettledDue(due);
    }
}
