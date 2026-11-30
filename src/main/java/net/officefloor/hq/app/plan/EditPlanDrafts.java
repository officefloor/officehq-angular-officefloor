package net.officefloor.hq.app.plan;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.DraftAmounts;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.plugin.variable.Val;

/**
 * After the plan's amount has changed (and PLAN_CHANGED is recorded), gives each claim the plan generated
 * that is still a draft the new amount, as the claim form would edit it (CLAIM_EDITED); claims in any
 * other status, or ones the form would refuse, keep theirs.
 */
public class EditPlanDrafts {
    public void edit(@Val ValidPlanAmount request, PlanRepository plans, ClaimRepository claims,
            PeriodRepository periods, Audit audit, Rollup rollup) {
        Set<String> sheets = new LinkedHashSet<>();
        for (var made : plans.madeClaims(request.plan().id())) {
            if (DraftAmounts.edit(made.getKey(), made.getValue(), request.user(), request.amount(), claims, periods, audit)) {
                sheets.add(made.getKey());
            }
        }
        for (String sheet : sheets) rollup.record(sheet, request.user());
    }
}
