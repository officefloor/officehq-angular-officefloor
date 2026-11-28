package net.officefloor.hq.app.pool;

import java.util.List;

/**
 * A pool: its id, name and members in the order added. A crew is also a pool (crew true): its id is the
 * crew's id negated, its members the lead and the crew's members at equal shares.
 */
public record PoolResponse(long id, String name, List<Member> members, boolean crew) {
    public PoolResponse(long id, String name, List<Member> members) {
        this(id, name, members, false);
    }

    /**
     * A member of a pool: a person (personId) or another pool (poolId), its share percent (two decimals)
     * and the dates of the membership (yyyy-mm-dd, inclusive; null: open-ended).
     */
    public record Member(Long personId, Long poolId, String share, String from, String to) {
    }
}
