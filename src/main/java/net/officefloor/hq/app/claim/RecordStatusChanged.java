package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the status change in the audit file, once every rule has let it through. */
public class RecordStatusChanged {
    public void record(@Val ValidStatusChange request, @Val ClaimResponse changed, @Val Resettlement resettlement,
            ClaimRepository repository, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        ClaimStatus.Action action = request.action();
        // A clerk's settling above the clerk limit left the claim pending.
        boolean pending = ClaimStatus.PENDING.name().equals(changed.status());
        // An opening whose due is above the review threshold left the claim in REVIEW.
        boolean review = ClaimStatus.REVIEW.name().equals(changed.status());
        String event = pending ? "CLAIM_PENDING" : review ? "CLAIM_REVIEW" : action.event;
        if (action == ClaimStatus.Action.REVIEW) {
            // The review, then the opening it makes (still unnumbered until settled).
            audit.record(ClaimAudit.line(action.event, request.sheetId(), request.user(), changed, null, repository));
            event = ClaimStatus.Action.OPEN.event;
        }
        String tail = "";
        if (!pending && (action == ClaimStatus.Action.SETTLE || action == ClaimStatus.Action.APPROVE)) {
            tail = " due=" + (changed.settledDue() == null ? "n/a" : changed.settledDue());
            if (action == ClaimStatus.Action.SETTLE && request.on() != null) tail += " on=" + request.on();
        } else if (action == ClaimStatus.Action.RESETTLE) {
            tail = resettlement.tail();
        } else if (action == ClaimStatus.Action.VOID && resettlement.wasSettled()) {
            tail = resettlement.reversedTail();
        } else if (action == ClaimStatus.Action.REJECT) {
            tail = " reason=" + request.reason();
        }
        if (action == ClaimStatus.Action.VOID && request.reason() != null) {
            tail += " reason=" + request.reason();
        }
        // A voided claim keeps its number, so its line carries it (a voided draft has none).
        audit.record(ClaimAudit.line(event, request.sheetId(), request.user(), changed, changed.number(), repository)
                + tail);
        // Everyone watching the person hears of a claim settled, approved or re-settled, in the order
        // they started watching, before the figures it moved.
        if (!pending && (action == ClaimStatus.Action.SETTLE || action == ClaimStatus.Action.APPROVE
                || action == ClaimStatus.Action.RESETTLE)) {
            String person = repository.personName(request.sheetId(), changed.personId());
            for (String watcher : repository.watchers(request.sheetId(), changed.personId())) {
                audit.record("NOTIFY sheet=" + request.sheetId() + " by=" + request.user() + " user=" + watcher
                        + " person=" + person + " number=" + changed.number());
            }
        }
        rollup.record(request.sheetId(), request.user());
    }
}
