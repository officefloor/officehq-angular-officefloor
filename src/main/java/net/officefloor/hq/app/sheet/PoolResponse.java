package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A pool on the sheet: its name, its members in the order added, the total of its members' shares (a retired
 * member's counts as given; two decimals) and whether it is balanced (the total is exactly 100.00).
 */
public record PoolResponse(String name, List<PoolMemberResponse> members, String totalShare, boolean balanced) {
}
