package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/**
 * Audits a part-settle as the split then the settle would have: CLAIM_SPLIT and CLAIM_OPENED, the figures the
 * split moved, then CLAIM_SETTLED (or CLAIM_PENDING) for the new claim and the figures the settle moved. The new
 * claim goes on.
 */
public class RecordClaimSettledPart {
    public Claim record(@Parameter PartSettle done, @Val Figures before, HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit, WatchRepository watches, Rollup rollup) {
        String user = AuditLine.user(request);
        new RecordClaimSplit().record(done.split(), request, log, people, audit);
        rollup.record(done.split().part().sheetId(), user, before, done.afterSplit());
        Claim settled = new RecordClaimSettled().record(done.settled(), request, log, people, audit, watches);
        rollup.record(settled.sheetId(), user, done.afterSplit());
        return settled;
    }
}
