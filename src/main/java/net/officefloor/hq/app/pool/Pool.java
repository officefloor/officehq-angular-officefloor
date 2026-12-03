package net.officefloor.hq.app.pool;

import java.util.List;

/** A pool on a sheet with its members in the order added. */
public record Pool(String name, List<PoolMember> members) {
}
