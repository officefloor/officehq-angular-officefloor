package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Assign a REVIEW claim to a user (the name trimmed); only a steward may. A blank user, any other status or anyone
 * else is refused and nothing changes. Writes REVIEW_ASSIGNED naming the claim, ending user=&lt;user&gt; (after
 * number= when the claim has a number).
 */
public class AssignReviewClaim {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ReviewAssignRequest request, @RequestHeader(name = "X-User", required = false) String user,
            SheetStore store, Audit audit, Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (!"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward may assign a claim's review.");
        }
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"REVIEW".equals(status)) {
            throw new InvalidSheetException("Only a REVIEW claim can be assigned for review; this one is " + status
                    + ".");
        }
        String to = request == null || request.user() == null ? "" : request.user().trim();
        if (to.isEmpty()) {
            throw new InvalidSheetException("Enter the user to assign the review to.");
        }
        if (to.length() > 200) {
            throw new InvalidSheetException("The user's name is too long.");
        }
        if (!store.assignReview(id, cid, to)) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        String number = store.claimNumber(id, cid);
        audit.record(AuditLines.line("REVIEW_ASSIGNED", id, user, "person=" + facts.person(),
                "amount=" + facts.amount(), "date=" + facts.date(), number == null ? null : "number=" + number,
                "user=" + to));
        sheet.set(SheetResponse.of(id, store));
    }
}
