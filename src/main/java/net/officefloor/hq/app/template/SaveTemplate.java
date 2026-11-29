package net.officefloor.hq.app.template;

import net.officefloor.plugin.variable.Val;

/** Stores the template, replacing one of the same name. */
public class SaveTemplate {
    public void save(@Val ValidTemplate template, TemplateRepository repository) {
        repository.save(template.sheetId(), template.name(), template.amount(), template.note(), template.user());
    }
}
