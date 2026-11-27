package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Comment a claim (in any status): the comment is kept with its user and the sheet's today, and COMMENT_ADDED is
 * written, naming the claim like every claim line and ending text=. An empty comment, a viewer or an archived
 * sheet is refused and nothing is written.
 */
public class CommentClaim {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody CommentRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        String text = request == null || request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidSheetException("A comment cannot be empty.");
        }
        if (text.length() > 2000) {
            throw new InvalidSheetException("A comment can be at most 2000 characters.");
        }
        store.ensure(id);
        if (store.claimStatus(id, cid) == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        LocalDate today = store.today(id);
        store.addClaimComment(id, cid, user, today, text);
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        String line = AuditLines.claimLine(store.claimNumber(id, cid), "COMMENT_ADDED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date());
        audit.record(line + " text=" + text);
        sheet.set(SheetResponse.of(id, store));
    }
}
