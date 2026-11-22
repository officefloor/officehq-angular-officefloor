package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the pool and record it. */
public class SavePool {
    public void save(@Val PoolChange change, PoolRepository pools, Audit audit) {
        pools.add(change.sheetId(), change.name());
        audit.record("POOL_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " name=" + change.name());
    }
}
