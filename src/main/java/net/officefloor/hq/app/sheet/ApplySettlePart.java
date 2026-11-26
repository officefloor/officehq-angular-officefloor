package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Part-settles an OPEN claim: splits the amount off it exactly as a split does (CLAIM_SPLIT, CLAIM_OPENED and the
 * moved figures), then settles the new claim by the user exactly as a settle does (CLAIM_SETTLED, or CLAIM_PENDING
 * above the clerk limit). The settle's four-eyes and proof rules are judged on the original claim (the new claim's
 * opener is the user). A split or a settle that would be refused refuses the whole action and writes nothing.
 */
public class ApplySettlePart {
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
        // every settle refusal is judged before anything is written: on the original claim
        ApplyClaimStatus.checkSettle(id, cid, user, repository);
        Sheet before = repository.find(id);
        long nid = ApplySplit.split(id, cid, split.amount(), user, audit, repository);
        Sheet afterSplit = repository.find(id);
        audit.rollup(id, user, before, afterSplit);
        sheet.set(ApplyClaimStatus.change(id, nid, new ClaimAction(ClaimAction.Kind.SETTLE, null), user, audit,
                repository, true));
    }
}
