package net.officefloor.hq.app.pool;

import java.util.List;

/** The sheet's pools, in the order they were added. */
public record PoolsResponse(List<PoolResponse> pools) {
}
