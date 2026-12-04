package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to SETTLED, refusing it when its status does not allow, and fixes its due at its person's
 * grade's rate as it is now (none when the grade has no rate); the claim as it now is goes on.
 */
public class SettleClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, PersonRepository people,
            RateRepository rates) throws InvalidClaimStatusException {
        Claim settled = ClaimStatusChange.to(claim, ClaimStatus.SETTLED, repository);
        Person person = people.find(claim.sheetId(), claim.personId());
        Long due = person == null ? null : rates.list(claim.sheetId()).stream()
                .filter(r -> r.grade().equals(person.grade()))
                .findFirst()
                .map(r -> Claim.dueCents(claim.amountCents(), r.basisPoints()))
                .orElse(null);
        repository.setSettledDue(claim.id(), due);
        return settled.withSettledDue(due);
    }
}
