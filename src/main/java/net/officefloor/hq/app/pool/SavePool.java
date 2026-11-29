package net.officefloor.hq.app.pool;

import net.officefloor.plugin.variable.Val;

/** Stores the new pool. */
public class SavePool {
    public void save(@Val ValidPool pool, PoolRepository repository) {
        repository.add(pool.sheetId(), pool.name(), pool.user());
    }
}
