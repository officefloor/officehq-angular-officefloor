package net.officefloor.hq.app.pool;

import java.math.RoundingMode;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the pool member and record it. */
public class SavePoolMember {
    public void save(@Val PoolMemberChange change, PoolRepository pools, Audit audit) {
        if (change.memberPool() != null) {
            pools.addPoolMember(change.sheetId(), change.pool(), change.memberPool(), change.share(), change.from(), change.to());
        } else {
            pools.addMember(change.sheetId(), change.pool(), change.personId(), change.share(), change.from(), change.to());
        }
        audit.record("POOL_MEMBER_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " pool=" + change.pool()
                + " name=" + change.personName() + " share=" + change.share().setScale(2, RoundingMode.HALF_UP).toPlainString()
                + (change.from() == null ? "" : " from=" + change.from()) + (change.to() == null ? "" : " to=" + change.to()));
    }
}
