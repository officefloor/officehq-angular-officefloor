package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the comment just added (COMMENT_ADDED, naming the claim like every claim line, then text=); the claim goes on. */
public class RecordCommentAdded {
    public Claim record(@Parameter Claim claim, @Val CommentRequest comment, HttpServletRequest request,
            PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "COMMENT_ADDED", claim, AuditLine.user(request), people, "text=" + comment.text());
        return claim;
    }
}
