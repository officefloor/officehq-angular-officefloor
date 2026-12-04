package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.person.HoldSpan;
import net.officefloor.hq.app.person.Person;

/**
 * Each person's cut total as the people screen shows it: their cuts of the pot across every pool they are a member of,
 * on the sheet's today. Mirrors the front end's pool cuts: a pool's cuts are worked out only when it is balanced (its
 * in-dates shares total 100.00) and it has a pot (the sheet's pot, or for a pool that is a member of another its cut
 * there); each member's cut is the pot times their share over the shares of the members with a cut, rounded half to
 * even, a retired or held member cuts 0, and the remainder goes to the smallest non-zero cut (the latest added on a tie,
 * else the last added member with a share).
 */
public final class PoolCuts {

    private PoolCuts() {
    }

    /** Each person's cut total (two decimals) by person id; a person with no cut is left out. */
    public static Map<Long, BigDecimal> personCuts(List<Pool> pools, BigDecimal pot, List<Person> people, String today) {
        Set<Long> retired = new HashSet<>();
        Set<Long> held = new HashSet<>();
        for (Person p : people) {
            if (p.retiredFrom() != null) {
                retired.add(p.id());
            }
            if (today != null && p.holds() != null && HoldSpan.anyCovers(p.holds(), today)) {
                held.add(p.id());
            }
        }
        Map<String, Map<String, Long>> cuts = poolCuts(pools, pot == null ? null : toCents(pot), retired, held, today);
        Map<Long, Long> cents = new HashMap<>();
        for (Pool pool : pools) {
            Map<String, Long> c = cuts.get(pool.name());
            if (c == null) {
                continue;
            }
            for (PoolMember m : pool.members()) {
                if (m.personId() == null) {
                    continue;
                }
                cents.merge(m.personId(), c.getOrDefault(key(m), 0L), Long::sum);
            }
        }
        Map<Long, BigDecimal> out = new HashMap<>();
        cents.forEach((id, c) -> out.put(id, BigDecimal.valueOf(c, 2)));
        return out;
    }

    private static Map<String, Map<String, Long>> poolCuts(List<Pool> pools, Long potCents, Set<Long> retired,
            Set<Long> held, String today) {
        Map<String, Pool> parent = new HashMap<>();
        for (Pool p : pools) {
            for (PoolMember m : p.members()) {
                if (m.pool() != null) {
                    parent.put(m.pool(), p);
                }
            }
        }
        Map<String, Map<String, Long>> memo = new HashMap<>();
        for (Pool p : pools) {
            cutsFor(p, 0, parent, memo, potCents, retired, held, today);
        }
        return memo;
    }

    private static Map<String, Long> cutsFor(Pool pool, int depth, Map<String, Pool> parent,
            Map<String, Map<String, Long>> memo, Long sheetPot, Set<Long> retired, Set<Long> held, String today) {
        if (memo.containsKey(pool.name())) {
            return memo.get(pool.name());
        }
        Long potCents = null;
        Pool above = parent.get(pool.name());
        if (above == null) {
            potCents = sheetPot;
        } else if (depth < 10 && above.members().stream()
                .anyMatch(m -> pool.name().equals(m.pool()) && inDates(m, today))) {
            Map<String, Long> up = cutsFor(above, depth + 1, parent, memo, sheetPot, retired, held, today);
            potCents = up == null ? null : up.get("pool-" + pool.name());
        }
        Map<String, Long> cuts = totalShare(pool, today) == 10000 && potCents != null
                ? cutsOf(pool, potCents, retired, held, today)
                : null;
        memo.put(pool.name(), cuts);
        return cuts;
    }

    private static Map<String, Long> cutsOf(Pool pool, long potCents, Set<Long> retired, Set<Long> held,
            String today) {
        List<PoolMember> inForce = pool.members().stream().filter(m -> inDates(m, today)).toList();
        if (!inForce.isEmpty() && inForce.stream().allMatch(m -> isRetired(m, retired))) {
            return null;
        }
        Map<String, Long> cuts = new HashMap<>();
        long base = 0;
        for (PoolMember m : pool.members()) {
            if (hasCut(m, retired, held, today)) {
                base += hundredths(m.share());
            }
        }
        long sum = 0;
        String smallestId = null;
        long smallestCut = 0;
        String lastWithShare = null;
        for (PoolMember m : pool.members()) {
            String key = key(m);
            if (!inDates(m, today)) {
                continue;
            }
            if (!hasCut(m, retired, held, today) || base == 0) {
                cuts.put(key, 0L);
                continue;
            }
            long share = hundredths(m.share());
            long cut = divHalfEven(potCents * share, base);
            cuts.put(key, cut);
            sum += cut;
            if (share > 0) {
                lastWithShare = key;
            }
            if (cut != 0 && (smallestId == null || cut <= smallestCut)) {
                smallestId = key;
                smallestCut = cut;
            }
        }
        String to = smallestId != null ? smallestId : lastWithShare;
        if (to != null) {
            cuts.put(to, cuts.getOrDefault(to, 0L) + potCents - sum);
        }
        return cuts;
    }

    private static long totalShare(Pool pool, String today) {
        long total = 0;
        for (PoolMember m : pool.members()) {
            if (inDates(m, today)) {
                total += hundredths(m.share());
            }
        }
        return total;
    }

    private static boolean inDates(PoolMember m, String today) {
        if (today == null) {
            return true;
        }
        return (m.from() == null || m.from().compareTo(today) <= 0) && (m.to() == null || today.compareTo(m.to()) <= 0);
    }

    private static boolean isRetired(PoolMember m, Set<Long> retired) {
        return m.personId() != null && retired.contains(m.personId());
    }

    private static boolean hasCut(PoolMember m, Set<Long> retired, Set<Long> held, String today) {
        return !isRetired(m, retired) && inDates(m, today) && !(m.personId() != null && held.contains(m.personId()));
    }

    private static String key(PoolMember m) {
        return m.pool() != null ? "pool-" + m.pool() : String.valueOf(m.personId());
    }

    private static long hundredths(String share) {
        return new BigDecimal(share).movePointRight(2).longValue();
    }

    private static long toCents(BigDecimal amount) {
        return amount.movePointRight(2).longValue();
    }

    /** num / den rounded half to even (den > 0, num >= 0). */
    private static long divHalfEven(long num, long den) {
        long q = num / den;
        long twice = (num % den) * 2;
        if (twice > den || (twice == den && q % 2 == 1)) {
            return q + 1;
        }
        return q;
    }
}
