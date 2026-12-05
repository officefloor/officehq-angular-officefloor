package net.officefloor.hq.app.pool;

import java.util.List;

/** A pool and its members, in the order they were added. */
public record PoolResponse(String name, List<Member> members) {

    /**
     * A member: a person (personId, memberPool null) or another pool (memberPool its name, personId null), and the
     * share percent written with two decimals.
     */
    public record Member(String personId, String memberPool, String name, String share) {
    }

    public static String percent(int cents) {
        return (cents / 100) + "." + String.format("%02d", cents % 100);
    }
}
