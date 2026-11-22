package net.officefloor.hq.app.template;

import java.math.RoundingMode;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the template (replacing one of the same name) and record it. */
public class SaveTemplate {
    public void save(@Val TemplateChange change, TemplateRepository templates, Audit audit) {
        templates.save(change.sheetId(), change.name(), change.amount(), change.note());
        audit.record("TEMPLATE_SAVED sheet=" + change.sheetId() + " by=" + change.user() + " name=" + change.name()
                + " amount=" + change.amount().setScale(2, RoundingMode.HALF_UP).toPlainString() + " note=" + change.note());
    }
}
