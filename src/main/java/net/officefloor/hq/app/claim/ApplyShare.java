package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Share a claim with another person on the sheet. Refused (nothing written): a SETTLED, VOID or DELETED
 *  claim, a person not on the sheet, the claim's own person, a person already holding a share of it, or
 *  shares that would total more than 100.00. */
public class ApplyShare {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public void apply(@Val ShareInput input, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, Out<AddedShare> shareOut) throws InvalidClaimException {
        ClaimStatus status = claim.getStatus();
        if (status == ClaimStatus.SETTLED || status == ClaimStatus.VOID || status == ClaimStatus.DELETED) {
            throw new InvalidClaimException("A " + status + " claim cannot be shared.");
        }
        Person holder = people.findByIdAndSheetId(input.personId(), sheet.getId())
                .orElseThrow(() -> new InvalidClaimException("No such person on this sheet."));
        if (holder.getId().equals(claim.getPersonId())) {
            throw new InvalidClaimException("A claim cannot be shared with its own person.");
        }
        if (claim.getShares().stream().anyMatch(s -> s.personId() == input.personId())) {
            throw new InvalidClaimException(holder.getName() + " already holds a share of the claim.");
        }
        BigDecimal total = claim.getShares().stream().map(ClaimShare::share).reduce(input.share(), BigDecimal::add);
        if (total.compareTo(HUNDRED) > 0) {
            throw new InvalidClaimException("The shares would total " + total.setScale(2).toPlainString()
                    + ", more than 100.00.");
        }
        ClaimShare share = new ClaimShare(input.personId(), input.share());
        claim.addShare(share);
        repository.save(claim);
        shareOut.set(new AddedShare(holder.getName(), share));
    }
}
