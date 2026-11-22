package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.List;

/** A pool of a sheet: its name and members, in the order added. */
public record Pool(String name, List<Member> members) {

    /** A member: the person, their share percent, and whether they are retired (a retirement date set). */
    public record Member(long personId, String name, BigDecimal share, boolean retired) {
    }
}
