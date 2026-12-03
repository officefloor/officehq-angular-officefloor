package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/comments: add a comment to a claim (in any status), kept with
 * the signed-in user and the sheet's today, audit it (COMMENT_ADDED naming the claim like every claim line,
 * ending text=) and answer with the claim. Refused, writing nothing, for an empty comment.
 */
public class AddClaimComment {
    public void comment(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody CommentRequest request, ClaimStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        String text = request == null || request.text() == null ? "" : request.text().replaceAll("[\\r\\n]+", " ").trim();
        if (text.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the comment's text.");
        }
        if (text.length() > 4000) {
            throw new InvalidSheetRequestException("A comment is at most 4000 characters.");
        }
        Claim after = store.comment(sheet, id, by, text);
        audit.record("COMMENT_ADDED sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "") + " text=" + text);
        response.send(after);
    }
}
