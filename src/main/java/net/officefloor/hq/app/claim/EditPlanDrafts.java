package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.plan.Plan;
import net.officefloor.hq.app.plan.PlanAmountChange;
import net.officefloor.hq.app.plan.PlanRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * After a plan's amount changes, each claim it generated that is still DRAFT takes the new amount, by plan date, edited as
 * the claim form edits it (keeping its date, note, reference and tags; on the sheet it was made on, by that sheet's rules
 * and in its audit). A claim in any other status keeps its amount, as does a draft the claim form would refuse to edit.
 */
public class EditPlanDrafts {
    public void edit(@Val PlanAmountChange change, PlanRepository plans, ClaimRepository claims, PersonRepository people,
            PeriodRepository periods, SettingsRepository settings, Audit audit, Rollup rollup) {
        Plan plan = plans.find(change.sheetId(), change.planId()).orElse(null);
        if (plan == null) {
            return;
        }
        String on = plan.targetSheet() != null ? plan.targetSheet() : change.sheetId();
        if (!on.equals(change.sheetId()) && (settings.isViewer(on, change.user()) || settings.isArchived(on))) {
            return;
        }
        periods.lockSheet(on);
        for (long id : plans.claimIds(plan.id())) {
            Claim claim = claims.find(on, id).orElse(null);
            if (claim == null || claim.status() != ClaimStatus.DRAFT) {
                continue;
            }
            ClaimChange edit = new ClaimChange(on, change.user(), change.amount(), claim.date(), claim.note(),
                    claim.corrects(), claim.ref(), claim.tags());
            try {
                ClaimEdit.edit(id, edit, claim.date(), claims, people, periods, audit, rollup);
            } catch (ClaimNotFoundException | InvalidClaimException refused) {
                // The claim form would refuse this edit: the claim keeps its amount.
            }
        }
    }
}
