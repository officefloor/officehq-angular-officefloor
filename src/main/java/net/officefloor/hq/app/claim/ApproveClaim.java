package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward approves a PENDING claim: it becomes SETTLED, taking its number (when it has none yet), with its due frozen at this moment — its figure
 * (the one bound by a statement, else live) with its late charge on the sheet's today. Refused, changing
 * nothing, when the claim is not PENDING, the user is neither a steward nor the person's approver, or the user opened or last edited the claim, or it has no proofs
 * and its due is above the proof threshold in force for it (its grade's on its date, else the sheet's).
 */
public class ApproveClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, PersonRepository people,
            RateRepository rates, SettingsRepository settings, SheetRepository sheets,
            net.officefloor.hq.app.period.PeriodRepository periods, HttpServletRequest request)
            throws InvalidClaimStatusException {
        String user = AuditLine.user(request);
        StewardCheck.check(claim, settings, people, user, "approve");
        if (claim.openedBy() != null && claim.openedBy().equals(user)) {
            throw new InvalidClaimStatusException("The user who opened a claim cannot approve it.");
        }
        if (user.equals(repository.editedBy(claim.id()))) {
            throw new InvalidClaimStatusException("The user who last edited a claim cannot approve it.");
        }
        Long due = SettlingDue.of(claim, repository, people, rates, settings, sheets);
        ProofCheck.check(claim, due, settings, people, repository, "approved");
        if (!repository.changeStatus(claim.id(), ClaimStatus.PENDING, ClaimStatus.SETTLED)) {
            throw new InvalidClaimStatusException("Only a PENDING claim can be approved.");
        }
        repository.setSettledDue(claim.id(), due);
        return SettleClaim.numbered(claim.withStatus(ClaimStatus.SETTLED).withSettledDue(due), repository, sheets,
                settings, periods);
    }
}
