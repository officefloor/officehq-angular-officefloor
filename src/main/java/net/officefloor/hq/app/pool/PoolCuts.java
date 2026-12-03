package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.person.HoldFrom;
import net.officefloor.hq.app.person.PersonResponse;

/**
 * Each person's cut total across the sheet's pools, worked out exactly as the screen does: a top-level pool shares
 * the pot, a nested pool shares its cut in its parent; while a pool is balanced (100.00) each member with a cut
 * share (not retired, not held on today) takes the pot times their share over those shares, rounded half to even,
 * and the remainder goes to the smallest non-zero cut (latest added on a tie), else to the last member with a share.
 */
public final class PoolCuts {

    private PoolCuts() {
    }

    /** Each person's cut total (two decimals), by person id; a person with no cut is absent. */
    public static Map<Long, BigDecimal> personTotals(List<PoolResponse> pools, List<PersonResponse> people,
            BigDecimal pot, String today) {
        Set<Long> retired = new HashSet<>();
        Set<Long> known = new HashSet<>();
        Set<Long> held = new HashSet<>();
        for (PersonResponse p : people) {
            known.add(p.id());
            if (p.retiredFrom() != null) {
                retired.add(p.id());
            }
            if (today != null && HoldFrom.any(p.holds(), today)) {
                held.add(p.id());
            }
        }
        Map<String, PoolResponse> byName = new HashMap<>();
        Set<String> nested = new HashSet<>();
        for (PoolResponse p : pools) {
            byName.put(p.name(), p);
            for (PoolMemberResponse m : p.members()) {
                if (m.pool() != null) {
                    nested.add(m.pool());
                }
            }
        }
        Map<Long, BigInteger> totals = new LinkedHashMap<>();
        for (PoolResponse p : pools) {
            if (!nested.contains(p.name())) {
                share(p, pot == null ? null : pot.movePointRight(2).toBigIntegerExact(), 1, pools.size(), byName,
                        retired, known, held, today, totals);
            }
        }
        Map<Long, BigDecimal> out = new LinkedHashMap<>();
        totals.forEach((id, c) -> out.put(id, new BigDecimal(c, 2)));
        return out;
    }

    private static String key(PoolMemberResponse m) {
        return m.pool() != null ? "pool-" + m.pool() : String.valueOf(m.personId());
    }

    private static boolean inForce(PoolMemberResponse m, String day) {
        return day == null || ((m.from() == null || m.from().compareTo(day) <= 0)
                && (m.to() == null || day.compareTo(m.to()) <= 0));
    }

    private static BigInteger hundredths(String share) {
        return new BigDecimal(share).setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).toBigIntegerExact();
    }

    private static void share(PoolResponse pool, BigInteger pot, int depth, int poolCount,
            Map<String, PoolResponse> byName, Set<Long> retired, Set<Long> known, Set<Long> held, String today,
            Map<Long, BigInteger> totals) {
        List<PoolMemberResponse> members = pool.members().stream().filter(m -> inForce(m, today)).toList();
        BigInteger total = BigInteger.ZERO;
        for (PoolMemberResponse m : members) {
            total = total.add(hundredths(m.share()));
        }
        java.util.function.Predicate<PoolMemberResponse> isRetired = m -> m.pool() == null
                && (m.personId() != null && known.contains(m.personId()) ? retired.contains(m.personId())
                        : m.retired());
        java.util.function.Predicate<PoolMemberResponse> isHeld = m -> m.pool() == null && m.personId() != null
                && held.contains(m.personId());
        boolean allRetired = !members.isEmpty() && members.stream().allMatch(isRetired);
        Map<String, BigInteger> cents = new LinkedHashMap<>();
        if (pot != null && total.equals(BigInteger.valueOf(10000)) && !allRetired) {
            BigInteger sum = BigInteger.ZERO;
            String smallestKey = null;
            BigInteger smallestCut = null;
            String lastWithShare = null;
            BigInteger cutTotal = BigInteger.ZERO;
            for (PoolMemberResponse m : members) {
                cutTotal = cutTotal.add(cutShare(m, isRetired, isHeld));
            }
            for (PoolMemberResponse m : members) {
                BigInteger s = cutShare(m, isRetired, isHeld);
                BigInteger cut = s.signum() == 0 ? BigInteger.ZERO : roundHalfEven(pot.multiply(s), cutTotal);
                cents.put(key(m), cut);
                sum = sum.add(cut);
                if (s.signum() > 0) {
                    lastWithShare = key(m);
                }
                if (cut.signum() > 0 && (smallestCut == null || cut.compareTo(smallestCut) <= 0)) {
                    smallestKey = key(m);
                    smallestCut = cut;
                }
            }
            String to = smallestKey != null ? smallestKey : lastWithShare;
            if (to != null) {
                cents.put(to, cents.getOrDefault(to, BigInteger.ZERO).add(pot).subtract(sum));
            }
            for (Map.Entry<String, BigInteger> e : cents.entrySet()) {
                if (!e.getKey().startsWith("pool-")) {
                    totals.merge(Long.valueOf(e.getKey()), e.getValue(), BigInteger::add);
                }
            }
        }
        if (depth > poolCount) {
            return;
        }
        for (PoolMemberResponse m : members) {
            PoolResponse child = m.pool() != null ? byName.get(m.pool()) : null;
            if (child != null) {
                share(child, cents.get(key(m)), depth + 1, poolCount, byName, retired, known, held, today, totals);
            }
        }
    }

    private static BigInteger cutShare(PoolMemberResponse m, java.util.function.Predicate<PoolMemberResponse> retired,
            java.util.function.Predicate<PoolMemberResponse> held) {
        return retired.test(m) || held.test(m) ? BigInteger.ZERO : hundredths(m.share());
    }

    private static BigInteger roundHalfEven(BigInteger n, BigInteger d) {
        BigInteger[] qr = n.divideAndRemainder(d);
        BigInteger q = qr[0];
        int c = qr[1].shiftLeft(1).compareTo(d);
        if (c > 0 || (c == 0 && q.testBit(0))) {
            return q.add(BigInteger.ONE);
        }
        return q;
    }
}
