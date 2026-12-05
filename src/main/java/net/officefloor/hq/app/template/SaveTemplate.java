package net.officefloor.hq.app.template;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Saves the template on the sheet, replacing one of the same name. The template saved goes on. */
public class SaveTemplate {
    public Template save(@Val Template request, @Val Sheet sheet, TemplateRepository repository) {
        Template t = new Template(sheet.id(), request.name(), request.amountCents(), request.note());
        repository.save(t);
        return t;
    }
}
