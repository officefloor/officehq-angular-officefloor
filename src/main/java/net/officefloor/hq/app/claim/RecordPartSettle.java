package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/**
 * Records a part-settle once every rule has let it through: the split's lines (CLAIM_SPLIT, CLAIM_OPENED and
 * the figures it moved), then the settle's (CLAIM_SETTLED with its due, or CLAIM_PENDING; the watchers told;
 * the figures it moved).
 */
public class RecordPartSettle {
    public void record(@Val ValidSplit request, @Val PartSettled result, ClaimRepository repository, Audit audit,
            net.officefloor.hq.app.Rollup rollup) {
        SplitResponse split = result.split();
        audit.record(ClaimAudit.line("CLAIM_SPLIT", request.sheetId(), request.user(), split.original(),
                split.original().number(), repository) + " into=" + split.created().number());
        audit.record(ClaimAudit.line("CLAIM_OPENED", request.sheetId(), request.user(), split.created(),
                split.created().number(), repository));
        rollup.record(request.sheetId(), request.user());
        ClaimResponse settled = result.settled();
        boolean pending = ClaimStatus.PENDING.name().equals(settled.status());
        String event = pending ? "CLAIM_PENDING" : ClaimStatus.Action.SETTLE.event;
        String tail = pending ? "" : " due=" + (settled.settledDue() == null ? "n/a" : settled.settledDue());
        audit.record(ClaimAudit.line(event, request.sheetId(), request.user(), settled, settled.number(), repository) + tail);
        if (!pending) {
            String person = repository.personName(request.sheetId(), settled.personId());
            for (String watcher : repository.watchers(request.sheetId(), settled.personId())) {
                audit.record("NOTIFY sheet=" + request.sheetId() + " by=" + request.user() + " user=" + watcher
                        + " person=" + person + " number=" + settled.number());
            }
        }
        rollup.record(request.sheetId(), request.user());
    }
}
