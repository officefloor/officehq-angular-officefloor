package net.officefloor.hq.app.pool;

import java.util.List;

/**
 * A pool on a sheet with its members in the order added. A crew is a pool too (crew true): its lead and members at
 * equal shares, listed after the stored pools in the order the crews were added.
 */
public record Pool(String name, List<PoolMember> members, boolean crew) {
}
