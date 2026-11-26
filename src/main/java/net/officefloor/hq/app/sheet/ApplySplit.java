package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Splits an amount (more than 0.00, less than the claim's amount) off an OPEN claim: the claim keeps the rest and loses
 * any figure a statement bound it to; a new OPEN claim of the same person with the split-off amount, the same date and
 * note, the next number, opened by the user and with its due-by fixed now, is listed under the person, showing the
 * original's number as split-from. Writes CLAIM_SPLIT (the original with its remaining amount, ending
 * {@code into=<new number>}), CLAIM_OPENED for the new claim and the moved figures. Refused for a claim that is not
 * OPEN, deferred, with its due-by in a closed period (judged by the original claim alone), or for a user whose role may not open a claim.
 */
public class ApplySplit {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidSplit split, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException, ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        if (cid < 0 || repository.claimStatus(id, cid) == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        Sheet before = repository.find(id);
        split(id, cid, split.amount(), user, audit, repository);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }

    /** Splits the amount off the claim of the (locked) sheet by the rules above, writing CLAIM_SPLIT and CLAIM_OPENED
     *  (not the moved figures); returns the new claim's id. A refused split throws and writes nothing. */
    static long split(String id, long cid, BigDecimal amount, String user, SheetAudit audit,
            SheetRepository repository) throws InvalidClaimStatusException, ClosedPeriodException {
        String by = user == null ? "" : user.trim();
        StoredClaim claim = repository.claim(id, cid);
        if (!repository.allowed(id, "open", by)) {
            throw new InvalidClaimStatusException("Your role may not open a claim, so it may not split one", true);
        }
        if (claim.status() != ClaimStatus.OPEN) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be split", true);
        }
        if (repository.isDeferred(id, cid)) {
            throw new InvalidClaimStatusException("A deferred claim cannot be split", true);
        }
        repository.checkOpenPeriod(id, claim.dueBy());
        if (amount.compareTo(claim.amount()) >= 0) {
            throw new InvalidClaimStatusException(
                    "The amount to split off must be less than the claim's amount of " + claim.amount(), true);
        }
        BigDecimal rest = claim.amount().subtract(amount).setScale(2);
        if (!repository.splitClaim(id, cid, rest)) {
            throw new InvalidClaimStatusException("A " + repository.claimStatus(id, cid) + " claim cannot be split",
                    true);
        }
        long pid = repository.claimPersonId(id, cid);
        // the new claim is a late entry when the due-by it is fixed with lies in a soft-closed period
        long nid = repository.addClaim(id, pid, amount, claim.date(), repository.claimNote(id, cid), null);
        repository.moveClaim(id, nid, ClaimStatus.OPEN, java.util.Set.of(ClaimStatus.DRAFT));
        String number = null; // numbered only when it is settled
        repository.setOpenedBy(id, nid, by);
        repository.setSplitFrom(id, nid, claim.number());
        repository.copyClaimTags(id, cid, nid);
        repository.logClaimStatus(id, nid, by);
        audit.claimEvent(id, user, "CLAIM_SPLIT", claim.person(), rest, claim.date(), claim.number(),
                " into=" + (number == null ? "" : number));
        audit.claimEvent(id, user, "CLAIM_OPENED", claim.person(), amount, claim.date(), number, "");
        return nid;
    }
}
