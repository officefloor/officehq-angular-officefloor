package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Part-settle an OPEN claim: split the amount off exactly as the split button does, then settle the new
 * claim at once as the settle button does (to PENDING when the clerk limit says so), with the four-eyes
 * rules and the proof rule judged on the original claim. A split or a settle that would be refused
 * refuses the whole action, writing nothing. Responds with the original, then the new claim.
 */
public class SettlePartClaim {
    public void settlePart(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimSplitRequest request, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup, WatchRepository watches,
            PlatformTransactionManager transactions, ObjectResponse<List<ClaimResponse>> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        ClaimResponse original = claims.find(id, cid);
        if (original == null) throw new InvalidSheetException("No such claim.");
        long newId;
        // All or nothing: the split and the settle run under a savepoint rolled back on any refusal, and
        // their audit records are held back until both went through.
        DefaultTransactionDefinition nested = new DefaultTransactionDefinition(TransactionDefinition.PROPAGATION_NESTED);
        TransactionStatus tx = transactions.getTransaction(nested);
        audit.hold();
        try {
            newId = SplitClaim.split(id, by, cid, request == null ? null : request.amount(), claims, periods,
                    settings, audit, rollup);
            ChangeClaimStatus.settleJudgedOn(id, by, newId, original, claims, periods, settings, audit, rollup, watches);
        } catch (InvalidSheetException | RuntimeException e) {
            transactions.rollback(tx);
            audit.discard();
            throw e;
        }
        transactions.commit(tx);
        audit.release();
        response.send(List.of(claims.find(id, cid), claims.find(id, newId)));
    }
}
