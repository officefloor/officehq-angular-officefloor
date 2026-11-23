package net.officefloor.hq.app.template;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.ClaimTemplate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the saved template in the audit file (once it is written). */
public class AuditTemplateSaved {

    public void audit(@Val ClaimTemplate template, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        audit.change("TEMPLATE_SAVED", sheet.getId(), Audit.user(http), "name=" + template.getName(),
                "amount=" + template.getAmount().setScale(2).toPlainString(), "note=" + template.getNote());
    }
}
