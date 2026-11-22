package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Settle each selected claim by the rules of settling one claim, in list order (people in the order they
 * were added, newest claim first within a person); a claim sent to PENDING counts as settled, and each that
 * cannot be settled is refused and left as it is.
 */
public class ApplyBulkSettle {
    public void apply(@Val BulkOpenChange change, ClaimRepository claims, PersonRepository people,
            RateRepository rates, PeriodRepository periods, SettingsRepository settings, SheetRepository sheets,
            Audit audit, Rollup rollup, WatchRepository watches, Out<BulkSettleResponse> out) {
        BulkClaims.Selection selection = BulkClaims.inListOrder(change.sheetId(), change.claimIds(), claims);
        ClaimStatusChange settle = new ClaimStatusChange(change.sheetId(), change.user(), ClaimStatus.Action.SETTLE);
        int settled = 0;
        int refused = selection.missing();
        java.util.List<Long> done = new java.util.ArrayList<>();
        for (Claim claim : selection.found()) {
            try {
                ClaimTransition.apply(String.valueOf(claim.id()), settle, claims, people, rates, periods, settings,
                        sheets, audit, rollup, watches);
                done.add(claim.id());
                settled++;
            } catch (ClaimNotFoundException | InvalidClaimException e) {
                refused++;
            }
        }
        if (!done.isEmpty()) {
            // a bulk settle that settles at least one claim is the sheet's next batch
            int batch = claims.nextSettleBatch(change.sheetId());
            for (Long id : done) {
                claims.setSettleBatch(change.sheetId(), id, batch);
            }
        }
        out.set(new BulkSettleResponse(settled, refused, sheets.lastSettleBatch(change.sheetId())));
    }
}
