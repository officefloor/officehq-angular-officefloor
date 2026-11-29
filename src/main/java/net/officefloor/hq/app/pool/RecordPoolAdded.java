package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added pool in the audit file, once every rule has let it through. */
public class RecordPoolAdded {
    public void record(@Val ValidPool pool, Audit audit) {
        audit.record("POOL_ADDED sheet=" + pool.sheetId() + " by=" + pool.user() + " name=" + pool.name());
    }
}
