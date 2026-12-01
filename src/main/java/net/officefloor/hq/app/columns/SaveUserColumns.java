package net.officefloor.hq.app.columns;

import net.officefloor.plugin.variable.Val;

/** Save the user's people-list columns. It is a preference of the screen, so it writes no audit line. */
public class SaveUserColumns {
    public void save(@Val UserColumnsResponse chosen, ColumnsRepository repository) {
        repository.save(chosen.user(), chosen.hidden());
    }
}
