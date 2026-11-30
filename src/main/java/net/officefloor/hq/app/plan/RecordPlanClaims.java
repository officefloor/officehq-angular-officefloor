package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimChecks;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.plugin.variable.Val;

/** Records each claim a generate made as a claim add, in the order made, then the figures they moved, each on
 * the sheet the claim was made on (a plan naming a descendant sheet writes in that sheet's audit). */
public class RecordPlanClaims {
    public void record(@Val ValidGenerate request, @Val GeneratedClaims generated, ClaimRepository claims, Audit audit,
            Rollup rollup) {
        for (var made : generated.claims()) {
            ClaimChecks.recordAdded(audit, made.request(), made.claim(), claims);
            rollup.record(made.claim().sheetId(), request.user());
        }
    }
}
