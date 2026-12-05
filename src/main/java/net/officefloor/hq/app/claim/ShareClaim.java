package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Shares the claim with another person on the sheet. Refused (nothing written) for the claim's own person, a person
 * already holding a share, shares that would total more than 100.00, or a SETTLED, VOID or DELETED claim.
 */
public class ShareClaim {
    public Claim apply(@Val Claim claim, @Val ValidShare share, PersonRepository people, ClaimShares shares)
            throws InvalidClaimStatusException {
        ClaimStatus s = claim.status();
        if (s == ClaimStatus.SETTLED || s == ClaimStatus.VOID || s == ClaimStatus.DELETED) {
            throw new InvalidClaimStatusException("A " + s + " claim cannot be shared.");
        }
        Person holder = people.find(claim.sheetId(), share.personId());
        if (holder == null) {
            throw new InvalidClaimStatusException("No such person on this sheet.");
        }
        if (holder.id() == claim.personId()) {
            throw new InvalidClaimStatusException("A claim cannot be shared with its own person.");
        }
        List<ClaimShares.Share> held = shares.of(claim.sheetId(), claim.id());
        if (held.stream().anyMatch(h -> h.personId() == holder.id())) {
            throw new InvalidClaimStatusException(holder.name() + " already holds a share of this claim.");
        }
        long total = held.stream().mapToLong(ClaimShares.Share::shareBp).sum() + share.shareBp();
        if (total > 10000) {
            throw new InvalidClaimStatusException("A claim's shares cannot total more than 100.00.");
        }
        shares.add(claim.sheetId(), claim.id(), holder.id(), share.shareBp());
        return claim;
    }
}
