package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Comment on a claim (any status): keeps the trimmed text with its writer and the sheet's today, and writes
 * COMMENT_ADDED. An empty comment, a viewer and an archived sheet are refused, writing nothing.
 */
public class CommentClaim {
    public void comment(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimCommentRequest request, ClaimRepository claims, SettingRepository settings, Audit audit,
            ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid = ClaimIds.parse(claimId);
        String text = request == null || request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) throw new InvalidSheetException("Enter a comment.");
        if (text.length() > 2000) throw new InvalidSheetException("A comment is at most 2000 characters.");
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        LocalDate today = claims.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        claims.comment(id, cid, by, today, text);
        audit.record("COMMENT_ADDED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number())
                + " text=" + text);
        response.send(claims.find(id, cid));
    }
}
