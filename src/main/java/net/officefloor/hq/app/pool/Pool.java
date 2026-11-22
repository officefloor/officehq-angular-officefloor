package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.List;

/** A pool of a sheet: its name and members, in the order added. */
public record Pool(String name, List<Member> members) {

    /**
     * A member: the person, their share percent, and whether they are retired (a retirement date set); or, when
     * {@code pool} is set, another pool of the sheet (personId 0, name the pool's name, never retired).
     */
    public record Member(long personId, String name, BigDecimal share, boolean retired, String pool) {

        public Member(long personId, String name, BigDecimal share, boolean retired) {
            this(personId, name, share, retired, null);
        }

        public boolean isPool() {
            return pool != null;
        }
    }
}
