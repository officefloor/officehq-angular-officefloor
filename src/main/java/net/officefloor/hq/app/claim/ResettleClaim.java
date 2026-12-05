package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward re-settles a SETTLED claim: its due is frozen again at the figure it would have today as an OPEN
 * claim bound by no statement — today's rates, grades, floor and late charge. Refused, changing nothing, when
 * the claim is not SETTLED or the user is not a steward.
 */
public class ResettleClaim {
    public ResettledClaim apply(@Val Claim claim, ClaimRepository repository, PersonRepository people,
            RateRepository rates, SettingsRepository settings, SheetRepository sheets, HttpServletRequest request)
            throws InvalidClaimStatusException {
        String user = AuditLine.user(request);
        if (claim.status() != ClaimStatus.SETTLED) {
            throw new InvalidClaimStatusException("Only a SETTLED claim can be re-settled; this one is "
                    + claim.status() + ".");
        }
        if (!"steward".equals(settings.role(claim.sheetId(), user))) {
            throw new InvalidClaimStatusException("Only a steward can re-settle a claim.");
        }
        Long old = SettlingDue.of(claim, repository, people, rates, settings, sheets);
        Claim asOpen = new Claim(claim.id(), claim.sheetId(), claim.personId(), claim.amountCents(), claim.date(),
                claim.note(), ClaimStatus.OPEN, claim.number(), null, claim.openedBy(), false, null,
                claim.corrects(), claim.dueBy(), claim.deferredUntil(), claim.proofs(), claim.splitFrom(), claim.lateEntry(), claim.remindedOn(), claim.ref(), claim.tags(), claim.mark(), claim.waived(), claim.held());
        Long due = SettlingDue.of(asOpen, repository, people, rates, settings, sheets);
        repository.setSettledDue(claim.id(), due);
        return new ResettledClaim(claim.withSettledDue(due), old);
    }
}
