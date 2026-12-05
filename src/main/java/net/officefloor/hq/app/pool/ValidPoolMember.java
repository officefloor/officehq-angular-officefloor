package net.officefloor.hq.app.pool;

/** A pool member that has been read and checked: the share in hundredths of a percent, 1..10000. */
public record ValidPoolMember(String pool, long personId, int shareCents) {
}
