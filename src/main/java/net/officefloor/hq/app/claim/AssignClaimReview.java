package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Assign a REVIEW claim's review to a user; writes REVIEW_ASSIGNED. Only a steward (or a user the
 * steward role is delegated to) may; a blank user, or a claim in any other status, is refused, writing
 * nothing. Responds with the claim.
 */
public class AssignClaimReview {
    public void assign(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimReviewAssignRequest request, ClaimRepository claims, SettingRepository settings,
            Audit audit, ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can assign a review.");
        long cid = ClaimIds.parse(claimId);
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!claim.status().equals("REVIEW"))
            throw new InvalidSheetException("Only a claim in REVIEW can have its review assigned.");
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSheetException("Enter the user to assign the review to.");
        if (user.length() > 200) throw new InvalidSheetException("The user's name is too long.");
        if (user.chars().anyMatch(Character::isWhitespace))
            throw new InvalidSheetException("The review must be assigned to a single user name.");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        claims.setReviewUser(id, cid, user);
        audit.record("REVIEW_ASSIGNED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date() + " user=" + user);
        response.send(claims.find(id, cid));
    }
}
