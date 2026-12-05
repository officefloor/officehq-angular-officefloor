package net.officefloor.hq.app.template;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the template just saved (TEMPLATE_SAVED name amount note); the template goes on to the next step. */
public class RecordTemplateSaved {
    public Template record(@Parameter Template t, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("TEMPLATE_SAVED", t.sheetId(), AuditLine.user(request),
                "name=" + t.name(), "amount=" + Claim.money(t.amountCents()), "note=" + t.note()));
        return t;
    }
}
