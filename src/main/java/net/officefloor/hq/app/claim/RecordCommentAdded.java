package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added comment in the audit file, once every rule has let it through. */
public class RecordCommentAdded {
    public void record(@Val ValidComment request, @Val ClaimResponse claim, ClaimRepository repository, Audit audit) {
        audit.record(ClaimAudit.line("COMMENT_ADDED", request.sheetId(), request.user(), claim, claim.number(),
                repository) + " text=" + request.text());
    }
}
