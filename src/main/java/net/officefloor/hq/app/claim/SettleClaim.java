package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to SETTLED, refusing it when its status does not allow, and fixes its due at its person's
 * grade's rate in force on its date (none when the grade has no rate); the claim as it now is goes on.
 * The user who opened the claim may not settle it (four eyes): that is refused and nothing changes.
 */
public class SettleClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, PersonRepository people,
            RateRepository rates, HttpServletRequest request) throws InvalidClaimStatusException {
        if (claim.status() == ClaimStatus.OPEN && claim.openedBy() != null
                && claim.openedBy().equals(AuditLine.user(request))) {
            throw new InvalidClaimStatusException("The user who opened a claim cannot settle it.");
        }
        Claim settled = ClaimStatusChange.to(claim, ClaimStatus.SETTLED, repository);
        Person person = people.find(claim.sheetId(), claim.personId());
        Long due = person == null ? null : Rate.inForce(rates.list(claim.sheetId()), person.grade(), claim.date())
                .map(r -> Claim.dueCents(claim.amountCents(), r.basisPoints()))
                .orElse(null);
        repository.setSettledDue(claim.id(), due);
        return settled.withSettledDue(due);
    }
}
