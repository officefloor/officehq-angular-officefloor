package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Voids each selected claim of the sheet that can be voided, in list order (people in their order, newest claim
 * first within a person), with the chosen void reason, exactly as voiding the claim on its own (its CLAIM_VOIDED and
 * rollup records); each that cannot be voided is left as it is and counted as refused.
 */
public class ApplyBulkVoid {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody BulkVoidRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<BulkVoidResult> result) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        ApplyBulkOpen.BulkOutcome outcome = ApplyBulkOpen.run(id, request == null ? null : request.claimIds(),
                new ClaimAction(ClaimAction.Kind.VOID, reason.isEmpty() ? null : reason), user, audit, repository);
        result.set(new BulkVoidResult(outcome.sheet(), outcome.done(), outcome.refused()));
    }
}
