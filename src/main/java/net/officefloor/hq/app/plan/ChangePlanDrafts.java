package net.officefloor.hq.app.plan;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimLines;
import net.officefloor.hq.app.claim.ClaimLocks;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.PlannedClaimEdit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/**
 * Gives the plan's new amount to the claims it generated that are still DRAFT, oldest date first, each as the claim
 * form would edit it (CLAIM_EDITED, then the figures it moved); a claim the form would refuse, or in any other status,
 * keeps its amount. The plan goes on.
 */
public class ChangePlanDrafts {
    public Plan change(@Parameter Plan plan, PlanRepository plans, ClaimRepository claims, ClaimLines lines,
            ClaimLocks locks, PeriodRepository periods, PersonRepository people, Rollup rollup, Audit audit,
            HttpServletRequest request, SettingsRepository settings, SheetRepository sheets) {
        String user = AuditLine.user(request);
        String on = plan.claimSheetId();
        if (!on.equals(plan.sheetId()) && (settings.isViewer(on, user) || sheets.isArchived(on))) {
            return plan; // as generating: a descendant the user may not change is left as it is
        }
        for (long claimId : plans.madeClaimIds(plan.id())) {
            Claim claim = claims.find(on, claimId);
            if (claim == null) continue;
            Figures before = rollup.figures(on);
            if (PlannedClaimEdit.changeAmount(claim, plan.amountCents(), user, claims, lines, locks, periods, people,
                    audit)) {
                rollup.record(on, user, before);
            }
        }
        return plan;
    }
}
