package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Keeps the comment on the claim, by the user, on the sheet's today; the claim goes on. */
public class CommentClaim {
    public Claim apply(@Val Claim claim, @Val CommentRequest comment, HttpServletRequest request,
            ClaimComments comments, SheetRepository sheets) {
        comments.add(claim.sheetId(), claim.id(), AuditLine.user(request), sheets.today(claim.sheetId()),
                comment.text());
        return claim;
    }
}
