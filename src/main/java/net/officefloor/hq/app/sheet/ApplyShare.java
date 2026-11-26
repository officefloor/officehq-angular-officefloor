package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Gives another person of the sheet a share of a claim: writes CLAIM_SHARED (a claim line ending
 * {@code with=<person> share=<share>}), then the rollup of any totals that moved, and publishes the sheet. Refused,
 * writing nothing, for the claim's own person, a person already holding a share of it, shares that would total more
 * than 100.00, or a SETTLED, VOID or DELETED claim.
 */
public class ApplyShare {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidShare share, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        repository.lockSheet(id);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        if (current == ClaimStatus.SETTLED || current == ClaimStatus.VOID || current == ClaimStatus.DELETED) {
            throw new InvalidClaimException("A " + current + " claim cannot be shared");
        }
        if (!repository.personExists(id, share.personId())) {
            throw new InvalidClaimException("No such person on this sheet");
        }
        Long owner = repository.claimPersonId(id, cid);
        if (owner != null && owner == share.personId()) {
            throw new InvalidClaimException("A claim cannot be shared with its own person");
        }
        BigDecimal total = share.share();
        for (SheetRepository.StoredShare held : repository.claimShares(id, cid)) {
            if (held.personId() == share.personId()) {
                throw new InvalidClaimException("This person already holds a share of the claim");
            }
            total = total.add(held.share());
        }
        if (total.compareTo(HUNDRED) > 0) {
            throw new InvalidClaimException("A claim's shares total at most 100.00");
        }
        Sheet before = repository.find(id);
        StoredClaim claim = repository.claim(id, cid);
        repository.addClaimShare(id, cid, share.personId(), share.share());
        audit.claimEvent(id, user, "CLAIM_SHARED", claim.person(), claim.amount(), claim.date(), claim.number(),
                " with=" + repository.personName(id, share.personId()) + " share=" + share.share().toPlainString());
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
