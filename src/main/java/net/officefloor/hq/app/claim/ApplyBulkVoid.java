package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Void each selected claim, in list order (people in list positions, newest claim first within a person), exactly as
 * the row's void does: each voided claim writes its CLAIM_VOIDED and rollup lines; each refused is left as it is and
 * writes nothing.
 */
public class ApplyBulkVoid {
    public void apply(@Val BulkVoidChange change, ClaimRepository claims, PersonRepository people,
            RateRepository rates, PeriodRepository periods, SettingsRepository settings, SheetRepository sheets,
            Audit audit, Rollup rollup, WatchRepository watches, Out<BulkVoidResponse> out) {
        BulkClaims.Selection selection = BulkClaims.inListOrder(change.sheetId(), change.claimIds(), claims, people);
        ClaimStatusChange voiding = new ClaimStatusChange(change.sheetId(), change.user(), ClaimStatus.Action.VOID,
                change.reason());
        int voided = 0;
        int refused = selection.missing();
        for (Claim claim : selection.found()) {
            try {
                ClaimTransition.apply(String.valueOf(claim.id()), voiding, claims, people, rates, periods, settings,
                        sheets, audit, rollup, watches);
                voided++;
            } catch (ClaimNotFoundException | InvalidClaimException e) {
                refused++;
            }
        }
        out.set(new BulkVoidResponse(voided, refused));
    }
}
