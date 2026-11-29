package net.officefloor.hq.app.pool;

import java.util.List;

/**
 * A pool as the screen sees it: its members, the total of their shares (a retired member's share
 * counts as 0.00) and whether that total is exactly 100.00.
 */
public record PoolResponse(long id, String name, String totalShare, boolean balanced, List<Member> members) {

    /** A member of a pool: the person, their share and whether they are retired. */
    public record Member(long personId, String name, String share, boolean retired) {
    }
}
