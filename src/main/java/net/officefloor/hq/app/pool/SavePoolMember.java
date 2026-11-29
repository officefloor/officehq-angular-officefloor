package net.officefloor.hq.app.pool;

import net.officefloor.plugin.variable.Val;

/** Stores the new pool member. */
public class SavePoolMember {
    public void save(@Val ValidPoolMember member, PoolRepository repository) {
        repository.addMember(member.poolId(), member.personId(), member.memberPoolId(), member.share(), member.from(),
                member.to(), member.user());
    }
}
