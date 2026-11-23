package net.officefloor.hq.app.template;

import net.officefloor.hq.app.sheet.ClaimTemplate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Save the template on the sheet, replacing one of the same name. */
public class ApplyTemplate {

    public void apply(@Val ClaimTemplate template, @Val Sheet sheet, SheetRepository sheets) {
        sheet.saveTemplate(template);
        sheets.saveAndFlush(sheet); // a refused write fails here, before anything is audited
    }
}
