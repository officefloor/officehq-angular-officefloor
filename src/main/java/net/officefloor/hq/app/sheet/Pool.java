package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A pool of a sheet: its name, its members in the order they were added, the total of their shares (a retired
 * member's share counts as 0.00), two decimals, whether that total is exactly 100.00, and whether it is a crew's pool
 * (its members the crew's lead and members at equal shares; members cannot be added to it directly).
 */
public record Pool(String name, List<PoolMember> members, String totalShare, boolean balanced, boolean crew) {
    public Pool(String name, List<PoolMember> members, String totalShare, boolean balanced) {
        this(name, members, totalShare, balanced, false);
    }
}
