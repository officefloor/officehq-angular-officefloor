package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Settles the selected claims of the sheet by the signed-in user, all or nothing: when any of them cannot be settled
 * (any refusal settling it on its own would give; going to PENDING is not one) none is settled and every one counts
 * as refused. Otherwise each is settled in list order (people in their order, newest claim first within a person),
 * writing the same audit records as settling it on its own, then one BATCH_SETTLED line.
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
