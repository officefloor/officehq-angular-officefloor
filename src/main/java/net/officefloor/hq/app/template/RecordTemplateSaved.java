package net.officefloor.hq.app.template;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the saved template in the audit file, once every rule has let it through. */
public class RecordTemplateSaved {
    public void record(@Val ValidTemplate template, Audit audit) {
        audit.record("TEMPLATE_SAVED sheet=" + template.sheetId() + " by=" + template.user() + " name=" + template.name()
                + " amount=" + template.amount().toPlainString() + " note=" + template.note());
    }
}
