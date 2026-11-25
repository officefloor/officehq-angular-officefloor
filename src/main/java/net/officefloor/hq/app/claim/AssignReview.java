package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/review-user: a steward (or one acting as a steward under a
 * delegation) assigns a REVIEW claim's review to a user (trimmed). A blank user, a claim in any other
 * status, anyone else or an archived sheet is refused and writes nothing. Writes REVIEW_ASSIGNED (the
 * claim's fields, then user=<the assignee>).
 */
public class AssignReview {
    public void assign(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimReviewAssignRequest request, ClaimStore store, SettingsStore settings, Audit audit,
            ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String assignee = request == null || request.assignee() == null ? "" : request.assignee().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidClaimException("Only a steward can assign a claim's review.");
        if (assignee.isEmpty()) throw new InvalidClaimException("Enter the user to assign the review to.");
        if (assignee.chars().anyMatch(Character::isWhitespace))
            throw new InvalidClaimException("A user name has no spaces.");
        long id = UnlockClaim.id(claimId);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!"REVIEW".equals(claim.status()))
            throw new InvalidClaimException("Only a claim in REVIEW can have its review assigned.");
        if (!store.assignReview(sheet, id, assignee))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        String[] base = claim.auditFields(store.personName(sheet, claim.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + 1);
        fields[base.length] = "user=" + assignee;
        audit.change("REVIEW_ASSIGNED", sheet, user, fields);
        response.send(store.find(sheet, id));
    }
}
