package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonWatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;

/** Record a part-settle in the audit file (once the change is written) as its split and its settle
 *  would: the split's lines and the figures the split moved, then the settle's lines and the figures
 *  the settle moved. */
public class AuditPartSettle {

    public void audit(@Val Claim claim, @Val PartSettleMidway midway, @Val RollupSnapshot before, @Val Sheet sheet,
            ClaimRepository repository, PersonRepository people, PersonWatchRepository watches, RateRepository rates,
            StatementRepository statements, Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String user = Audit.user(http);
        AuditClaimSplit.record(claim, new SplitClaim(midway.claim()), midway.splitNumber(), sheet, people, audit, user);
        RollupLines.record(before, midway.afterSplit(), sheet, audit, user);
        AuditClaimAction.record(ClaimAction.SETTLE, midway.claim(), midway.number(), new ClaimReason(""), sheet,
                people, audit, user);
        AuditClaimAction.notifyWatchers(ClaimAction.SETTLE, midway.claim(), midway.number(), sheet, people, watches,
                audit, user);
        RollupLines.record(midway.afterSplit(), RollupSnapshot.of(sheet, people, repository, rates, statements),
                sheet, audit, user);
    }
}
