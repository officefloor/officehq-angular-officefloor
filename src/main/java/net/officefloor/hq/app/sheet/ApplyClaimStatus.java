package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Change a claim's status: open (DRAFT to OPEN), settle (OPEN to SETTLED) or void (DRAFT or OPEN to VOID).
 * A change the claim's status does not allow is refused and nothing changes. The user who opened a claim
 * may not settle it (four eyes). A clerk (any user not set as a steward) may settle only a claim whose due is
 * at or below the sheet's clerk limit, when there is one; a claim with no due is within any limit.
 */
public class ApplyClaimStatus {

    private record Transition(Set<String> from, String to, String event) {
    }

    private static final Map<String, Transition> ACTIONS = Map.of(
            "open", new Transition(Set.of("DRAFT"), "OPEN", "CLAIM_OPENED"),
            "settle", new Transition(Set.of("OPEN"), "SETTLED", "CLAIM_SETTLED"),
            "void", new Transition(Set.of("DRAFT", "OPEN"), "VOID", "CLAIM_VOIDED"));

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        String action = request == null || request.action() == null ? "" : request.action().trim();
        Transition t = ACTIONS.get(action);
        if (t == null) {
            throw new InvalidSheetException("The action must be open, settle or void.");
        }
        store.ensure(id);
        Rollup figures = Rollup.of(id, store);
        change(id, cid, t, user, store, audit);
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }

    /** Open one claim of the sheet as {@code user}: refused (nothing written) as a single open would be. */
    static void open(String id, long cid, String user, SheetStore store, Audit audit) throws InvalidSheetException {
        change(id, cid, ACTIONS.get("open"), user, store, audit);
    }

    /** Apply one transition to a claim, writing it and its audit line; a refusal throws before any write. */
    private static void change(String id, long cid, Transition t, String user, SheetStore store, Audit audit)
            throws InvalidSheetException {
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        store.checkOpenPeriod(id, store.claimDate(id, cid));
        if (!t.from().contains(status)) {
            throw new InvalidSheetException("A " + status + " claim cannot be changed to " + t.to() + ".");
        }
        String by = user == null ? null : user.trim();
        if ("SETTLED".equals(t.to())) {
            String opener = store.claimOpenedBy(id, cid);
            if (opener != null && opener.equals(by)) {
                throw new InvalidSheetException("The user who opened a claim cannot settle it.");
            }
            BigDecimal limit = store.clerkLimit(id);
            if (limit != null && !"steward".equals(store.role(id, by))) {
                String due = store.claimDue(id, cid, store.rates(id));
                if (due != null && new BigDecimal(due).compareTo(limit) > 0) {
                    throw new InvalidSheetException("A clerk can settle a claim only when its due is at or below the clerk limit ("
                            + limit.toPlainString() + ").");
                }
            }
        }
        if (!store.setClaimStatus(id, cid, status, t.to(), by)) {
            throw new InvalidSheetException("A " + status + " claim cannot be changed to " + t.to() + ".");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        // A voided claim keeps its number, so every line carries the number the claim has now.
        String number = store.claimNumber(id, cid);
        String line = AuditLines.claimLine(number, t.event(), id, user, "person=" + facts.person(),
                "amount=" + facts.amount(), "date=" + facts.date());
        if ("SETTLED".equals(t.to())) {
            String due = store.claimDue(id, cid, store.rates(id));
            line += " due=" + (due == null ? "n/a" : due);
        }
        audit.record(line);
    }
}
