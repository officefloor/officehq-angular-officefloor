package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added pool member in the audit file, once every rule has let it through. */
public class RecordPoolMemberAdded {
    public void record(@Val ValidPoolMember member, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record("POOL_MEMBER_ADDED sheet=" + member.sheetId() + " by=" + member.user() + " pool="
                + member.poolName() + " name=" + member.memberName() + " share=" + member.share().toPlainString()
                + (member.from() == null ? "" : " from=" + member.from())
                + (member.to() == null ? "" : " to=" + member.to()));
        // the member's cut counts against the cap, so it may move due-totals
        rollup.record(member.sheetId(), member.user());
    }
}
