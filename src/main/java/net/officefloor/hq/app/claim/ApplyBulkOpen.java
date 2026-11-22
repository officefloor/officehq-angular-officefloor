package net.officefloor.hq.app.claim;

import java.util.List;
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
 * Open each selected claim that can be opened, in list order (people in the order they were added,
 * newest claim first within a person), so they are numbered in that order; each that cannot be
 * opened is refused and left as it is.
 */
public class ApplyBulkOpen {
    public void apply(@Val BulkOpenChange change, ClaimRepository claims, PersonRepository people,
            RateRepository rates, PeriodRepository periods, SettingsRepository settings, SheetRepository sheets,
            Audit audit, Rollup rollup, WatchRepository watches, Out<BulkOpenResponse> out) {
        BulkClaims.Selection selection = BulkClaims.inListOrder(change.sheetId(), change.claimIds(), claims, people);
        List<Claim> found = selection.found();
        int refused = selection.missing();
        ClaimStatusChange open = new ClaimStatusChange(change.sheetId(), change.user(), ClaimStatus.Action.OPEN);
        int opened = 0;
        for (Claim claim : found) {
            try {
                ClaimTransition.apply(String.valueOf(claim.id()), open, claims, people, rates, periods, settings,
                        sheets, audit, rollup, watches);
                opened++;
            } catch (ClaimNotFoundException | InvalidClaimException e) {
                refused++;
            }
        }
        out.set(new BulkOpenResponse(opened, refused));
    }
}
