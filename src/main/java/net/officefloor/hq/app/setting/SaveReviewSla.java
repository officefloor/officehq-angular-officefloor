package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's review SLA (blank: none). */
public class SaveReviewSla {
    public void save(@Val ReviewSla days, @Val Sheet sheet, SettingsRepository repository) {
        repository.setReviewSla(sheet.id(), days.days());
    }
}
