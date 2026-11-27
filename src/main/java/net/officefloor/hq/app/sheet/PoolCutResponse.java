package net.officefloor.hq.app.sheet;

/** A pool member's cut as it stood at the end of a period: the period's name and the cut (null = none). */
public record PoolCutResponse(String period, String cut) {
}
