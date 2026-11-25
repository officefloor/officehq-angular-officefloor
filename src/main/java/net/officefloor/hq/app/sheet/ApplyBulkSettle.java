package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Settles each selected claim of the sheet by the signed-in user, in list order (people in their order, newest claim
 * first within a person), by exactly the rules of settling one claim; a claim that goes to PENDING counts as settled,
 * each that cannot be settled is left as it is and counted as refused. Each settle writes the same audit records as
 * settling the claim on its own.
 */
public class ApplyBulkSettle {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody BulkOpenRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<BulkSettleResult> result) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        ApplyBulkOpen.BulkOutcome outcome = ApplyBulkOpen.run(id, request == null ? null : request.claimIds(),
                ClaimAction.Kind.SETTLE, user, audit, repository);
        result.set(new BulkSettleResult(outcome.sheet(), outcome.done(), outcome.refused()));
    }
}
