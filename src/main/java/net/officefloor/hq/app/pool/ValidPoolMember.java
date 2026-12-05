package net.officefloor.hq.app.pool;

/**
 * A pool member that has been read and checked: a person (personId, memberPool null) or another pool (memberPool,
 * personId 0), with the share in hundredths of a percent, 1..10000.
 */
public record ValidPoolMember(String pool, long personId, String memberPool, int shareCents) {
}
