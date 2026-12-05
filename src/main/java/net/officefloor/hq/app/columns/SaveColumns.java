package net.officefloor.hq.app.columns;

import net.officefloor.plugin.variable.Val;

/** Saves the user's column choice (no audit line). */
public class SaveColumns {
    public void save(@Val UserColumns columns, ColumnsRepository repository) {
        repository.save(columns.user(), columns.hidden());
    }
}
