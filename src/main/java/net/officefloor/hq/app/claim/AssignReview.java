package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/review-assignee: a steward assigns a REVIEW claim's review to a
 * user, audits it (REVIEW_ASSIGNED naming the claim, ending user=&lt;user&gt;) and answers with it. Refused,
 * writing nothing, for anyone but a steward, a blank user, or a claim of any other status.
 */
public class AssignReview {
    public void assign(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ReviewAssignRequest request, ClaimStore store, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can assign a claim's review.");
        }
        Claim after = store.assignReview(sheet, id, request == null ? null : request.user());
        audit.record("REVIEW_ASSIGNED sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "")
                + " user=" + after.reviewAssignee());
        response.send(after);
    }
}
