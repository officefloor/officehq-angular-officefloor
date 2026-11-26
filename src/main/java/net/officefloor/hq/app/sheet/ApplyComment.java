package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated comment to a claim of the sheet (any status), kept with the user and the sheet's today, writes
 * COMMENT_ADDED (a claim line ending {@code text=<text>}) and publishes the sheet.
 */
public class ApplyComment {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidComment comment, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, ClaimNotFoundException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        StoredClaim claim = repository.claim(id, cid);
        repository.addComment(id, cid, user, comment.text());
        audit.claimEvent(id, user, "COMMENT_ADDED", claim.person(), claim.amount(), claim.date(), claim.number(),
                " text=" + comment.text());
        sheet.set(repository.find(id));
    }
}
