package net.officefloor.hq.app.pool;

import java.util.List;

/**
 * A pool on a sheet: its name, its members in the order added, the total of their shares (a retired
 * member's share counts as given; one whose dates do not include the sheet's today, counts as 0.00) and whether that total is exactly 100.00.
 * {@code crew} is true for a crew shown as a pool: its lead and members at equal shares, kept by the crew.
 */
public record Pool(String name, List<PoolMember> members, String totalShare, boolean balanced, boolean crew)
        implements java.io.Serializable {
}
