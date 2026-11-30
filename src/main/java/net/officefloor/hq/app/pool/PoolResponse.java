package net.officefloor.hq.app.pool;

import java.util.List;

/** A pool as the screen shows it: its name, its members, its total share (two decimals) and whether it is balanced. */
public record PoolResponse(String name, List<PoolMemberResponse> members, String totalShare, boolean balanced) {
}
