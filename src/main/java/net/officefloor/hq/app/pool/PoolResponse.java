package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * A pool as the screen shows it: its members' shares, the total share (a retired member's share counts as 0.00) and
 * whether it is balanced (the total exactly 100.00). Percents carry two decimals.
 */
public record PoolResponse(String name, List<MemberResponse> members, String totalShare, boolean balanced) {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    /** A member: a person (personId set, pool null) or another pool (personId blank, pool its name). */
    public record MemberResponse(String personId, String name, String share, boolean retired, String pool) {
    }

    public static PoolResponse from(Pool p) {
        BigDecimal total = BigDecimal.ZERO;
        for (Pool.Member m : p.members()) {
            if (!m.retired()) {
                total = total.add(m.share());
            }
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        return new PoolResponse(p.name(), p.members().stream().map(m -> new MemberResponse(m.isPool() ? "" : String.valueOf(m.personId()),
                m.name(), m.share().setScale(2, RoundingMode.HALF_UP).toPlainString(), m.retired(), m.pool())).toList(),
                total.toPlainString(), total.compareTo(HUNDRED) == 0);
    }
}
