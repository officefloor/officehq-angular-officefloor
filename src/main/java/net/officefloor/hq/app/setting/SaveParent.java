package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's parent sheet (blank: none). */
public class SaveParent {
    public void save(@Val Parent parent, @Val Sheet sheet, SheetRepository sheets) {
        sheets.setParent(sheet.id(), parent.sheetId());
    }
}
