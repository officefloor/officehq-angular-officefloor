package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/**
 * Each pool member's cut as the screen shows it live (the same rules as the screen's pool views): a member whose dates
 * do not include today is left out; a balanced pool shares out its pot (the sheet's pot for a pool that is a member of
 * none, else its cut in the pool above) over its members, a retired member or a person held today cutting 0.00 and
 * their share spread over the others; each cut half to even, the remainder going to the smallest non-zero cut (the
 * latest added on a tie; else the last member with a share). An unbalanced pool, one with no pot, or one whose every
 * member is retired has no cuts.
 */
@Service
public class PoolCuts {

    private final PoolRepository pools;
    private final PersonRepository people;
    private final SettingsRepository settings;
    private final SheetRepository sheets;

    public PoolCuts(PoolRepository pools, PersonRepository people, SettingsRepository settings, SheetRepository sheets) {
        this.pools = pools;
        this.people = people;
        this.settings = settings;
        this.sheets = sheets;
    }

    /** The key a member is shown by: the person's id, or pool-<name> for a member pool. */
    public static String key(Pool.Member m) {
        return m.isPool() ? "pool-" + m.pool() : Long.toString(m.personId());
    }

    /** Each pool's member cuts as they stand now on the sheet's today, by pool name then member key (in member order). */
    public Map<String, Map<String, BigDecimal>> now(String sheetId) {
        LocalDate today = sheets.find(sheetId).map(Sheet::today).orElse(null);
        BigDecimal pot = settings.get(sheetId, SettingsRepository.POT).map(String::trim).filter(s -> !s.isEmpty())
                .flatMap(PoolCuts::decimal).orElse(null);
        Set<Long> held = new HashSet<>();
        Map<Long, Boolean> retired = new HashMap<>();
        for (Person p : people.list(sheetId)) {
            retired.put(p.id(), p.retired());
            if (today != null && p.heldOn(today)) {
                held.add(p.id());
            }
        }
        return compute(pools.list(sheetId), retired, held, pot, today);
    }

    /** Each person's cut total now: their cut in every pool they are a member of, added up (people with none absent). */
    public Map<Long, BigDecimal> personTotals(String sheetId) {
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (Map<String, BigDecimal> pool : now(sheetId).values()) {
            pool.forEach((k, v) -> {
                if (!k.startsWith("pool-")) {
                    totals.merge(Long.parseLong(k), v, BigDecimal::add);
                }
            });
        }
        return totals;
    }

    private static Optional<BigDecimal> decimal(String s) {
        try {
            return Optional.of(new BigDecimal(s));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    static Map<String, Map<String, BigDecimal>> compute(List<Pool> all, Map<Long, Boolean> retiredById, Set<Long> held,
            BigDecimal sheetPot, LocalDate today) {
        Map<String, String> parent = new HashMap<>();
        for (Pool p : all) {
            for (Pool.Member m : p.members()) {
                if (m.isPool()) {
                    parent.put(m.pool(), p.name());
                }
            }
        }
        Map<String, List<Pool.Member>> current = new LinkedHashMap<>();
        Map<String, Long> totals = new HashMap<>();
        for (Pool p : all) {
            List<Pool.Member> members = p.members().stream().filter(m -> m.activeOn(today)).toList();
            current.put(p.name(), members);
            long cents = 0;
            for (Pool.Member m : members) {
                cents += cents(m.share());
            }
            totals.put(p.name(), cents);
        }
        Ctx ctx = new Ctx(current, totals, parent, retiredById, held,
                sheetPot == null ? null : cents(sheetPot));
        Map<String, Map<String, BigDecimal>> out = new LinkedHashMap<>();
        for (Pool p : all) {
            Map<String, Long> c = ctx.cutsFor(p.name());
            Map<String, BigDecimal> shown = new LinkedHashMap<>();
            if (c != null) {
                c.forEach((k, v) -> shown.put(k, BigDecimal.valueOf(v, 2)));
            }
            out.put(p.name(), shown);
        }
        return out;
    }

    private static long cents(BigDecimal value) {
        return value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
    }

    private static final class Ctx {
        final Map<String, List<Pool.Member>> current;
        final Map<String, Long> totals;
        final Map<String, String> parent;
        final Map<Long, Boolean> retiredById;
        final Set<Long> held;
        final Long sheetPot;
        final Map<String, Map<String, Long>> cutsOf = new HashMap<>();
        final Set<String> computed = new HashSet<>();
        final Set<String> visiting = new HashSet<>();

        Ctx(Map<String, List<Pool.Member>> current, Map<String, Long> totals, Map<String, String> parent,
                Map<Long, Boolean> retiredById, Set<Long> held, Long sheetPot) {
            this.current = current;
            this.totals = totals;
            this.parent = parent;
            this.retiredById = retiredById;
            this.held = held;
            this.sheetPot = sheetPot;
        }

        boolean retired(Pool.Member m) {
            return !m.isPool() && retiredById.getOrDefault(m.personId(), m.retired());
        }

        boolean noCut(Pool.Member m) {
            return retired(m) || (!m.isPool() && held.contains(m.personId()));
        }

        Map<String, Long> cutsFor(String name) {
            if (computed.contains(name)) {
                return cutsOf.get(name);
            }
            if (visiting.contains(name)) {
                return null;
            }
            visiting.add(name);
            List<Pool.Member> members = current.get(name);
            Long pot = null;
            String above = parent.get(name);
            if (above == null) {
                pot = sheetPot;
            } else if (current.containsKey(above)) {
                Map<String, Long> c = cutsFor(above);
                pot = c == null ? null : c.get("pool-" + name);
            }
            boolean allRetired = !members.isEmpty() && members.stream().allMatch(this::retired);
            Map<String, Long> result = pot != null && totals.get(name) == 10000 && !allRetired ? cuts(members, pot) : null;
            visiting.remove(name);
            computed.add(name);
            cutsOf.put(name, result);
            return result;
        }

        Map<String, Long> cuts(List<Pool.Member> members, long pot) {
            Map<String, Long> result = new LinkedHashMap<>();
            long divisor = 0;
            for (Pool.Member m : members) {
                if (!noCut(m)) {
                    divisor += cents(m.share());
                }
            }
            long total = 0;
            Pool.Member smallest = null;
            Pool.Member lastWithShare = null;
            for (Pool.Member m : members) {
                if (divisor <= 0 || noCut(m)) {
                    result.put(key(m), 0L);
                    continue;
                }
                long share = cents(m.share());
                long cut = cutCents(pot, share, divisor);
                result.put(key(m), cut);
                total += cut;
                if (share > 0) {
                    lastWithShare = m;
                }
                if (cut > 0 && (smallest == null || cut <= result.get(key(smallest)))) {
                    smallest = m;
                }
            }
            Pool.Member to = smallest != null ? smallest : lastWithShare;
            if (to != null) {
                result.put(key(to), result.getOrDefault(key(to), 0L) + pot - total);
            }
            return result;
        }

        static long cutCents(long pot, long share, long divisor) {
            BigInteger d = BigInteger.valueOf(divisor);
            BigInteger n = BigInteger.valueOf(pot).multiply(BigInteger.valueOf(share));
            BigInteger[] qr = n.divideAndRemainder(d);
            BigInteger q = qr[0];
            int cmp = qr[1].shiftLeft(1).compareTo(d);
            if (cmp > 0 || (cmp == 0 && q.testBit(0))) {
                q = q.add(BigInteger.ONE);
            }
            return q.longValueExact();
        }
    }
}
