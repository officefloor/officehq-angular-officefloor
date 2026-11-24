package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/comments: add a comment to a claim, kept with the user
 * who wrote it and the sheet's today. A blank comment, a viewer or an archived sheet is refused and
 * writes nothing. Writes COMMENT_ADDED (the claim's fields, then text=&lt;text&gt;).
 */
public class AddComment {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimCommentRequest request, ClaimStore store, SettingsStore roles, Audit audit,
            ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) throw new InvalidClaimException("Enter a comment.");
        if (text.length() > 2000) throw new InvalidClaimException("A comment can be at most 2000 characters.");
        long id = UnlockClaim.id(claimId);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        LocalDate today = store.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        store.comment(sheet, id, user, today, text);
        String[] base = claim.auditFields(store.personName(sheet, claim.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + 1);
        fields[base.length] = "text=" + text;
        audit.change("COMMENT_ADDED", sheet, user, fields);
        response.send(store.find(sheet, id));
    }
}
