package net.officefloor.hq.app.pool;

import java.math.BigInteger;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import org.springframework.stereotype.Service;

/**
 * Each person's cut total of the sheet's pot, as the screen shows it: their cuts across every pool they are a member
 * of on the sheet's today (a pool showing none adds nothing). A member's cut is the pot times their share divided by
 * the shares of the members with a cut, rounded half to even (a retired member, and a member on hold on the sheet's
 * today, cuts 0.00), with the remainder going to the member with the smallest non-zero cut (the latest added on a
 * tie; else the last member with a share). A pool is cut only when its shares total 100.00 and there is a pot; a pool
 * that is a member of another takes its cut there as its pot.
 */
@Service
public class PoolCuts {

    private final PoolRepository pools;
    private final PersonRepository people;
    private final SettingsRepository settings;

    public PoolCuts(PoolRepository pools, PersonRepository people, SettingsRepository settings) {
        this.pools = pools;
        this.people = people;
        this.settings = settings;
    }

    /** Each person's cut total in cents, by person id (only people with a cut in some pool). */
    public Map<Long, Long> byPerson(String sheetId, LocalDate today) {
        Set<String> retired = new HashSet<>();
        Set<String> held = new HashSet<>();
        for (Person p : people.list(sheetId)) {
            if (p.retired()) retired.add(String.valueOf(p.id()));
            if (today != null && p.holds() != null && p.holds().stream().anyMatch(h -> h.covers(today))) {
                held.add(String.valueOf(p.id()));
            }
        }
        return byPerson(pools.list(sheetId), today, settings.pot(sheetId), retired, held);
    }

    /** Each person's cut total in cents, by person id, from the pools as given. */
    public static Map<Long, Long> byPerson(List<PoolResponse> all, LocalDate today, Long pot, Set<String> retired,
            Set<String> held) {
        List<PoolResponse> list = new ArrayList<>();
        for (PoolResponse p : all) list.add(current(p, today));
        Map<String, Map<String, Long>> cutsOf = cutsByPool(all, list, pot, retired, held);
        Map<Long, Long> out = new LinkedHashMap<>();
        for (PoolResponse pool : list) {
            Map<String, Long> c = cutsOf.getOrDefault(pool.name(), Map.of());
            for (PoolResponse.Member m : pool.members()) {
                if (m.personId() == null) continue;
                Long cut = c.get(key(m));
                if (cut != null) out.merge(Long.valueOf(m.personId()), cut, Long::sum);
            }
        }
        return out;
    }

    private static Map<String, Map<String, Long>> cutsByPool(List<PoolResponse> all, List<PoolResponse> list, Long pot,
            Set<String> retired, Set<String> held) {
        Map<String, Integer> totals = new HashMap<>();
        Map<String, PoolResponse> byName = new HashMap<>();
        for (PoolResponse p : list) {
            totals.put(p.name(), p.members().stream().mapToInt(m -> shareCents(m.share())).sum());
            byName.put(p.name(), p);
        }
        Set<String> inner = new HashSet<>();
        for (PoolResponse p : all) {
            for (PoolResponse.Member m : p.members()) if (m.memberPool() != null) inner.add(m.memberPool());
        }
        Map<String, Map<String, Long>> cutsOf = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (PoolResponse pool : list) {
            if (!inner.contains(pool.name())) walk(pool, pot, seen, totals, byName, cutsOf, retired, held);
        }
        return cutsOf;
    }

    private static void walk(PoolResponse pool, Long pot, Set<String> seen, Map<String, Integer> totals,
            Map<String, PoolResponse> byName, Map<String, Map<String, Long>> cutsOf, Set<String> retired,
            Set<String> held) {
        if (!seen.add(pool.name())) return;
        Map<String, Long> c = totals.get(pool.name()) == 10000 && pot != null ? cuts(pool, pot, retired, held)
                : Map.of();
        cutsOf.put(pool.name(), c);
        for (PoolResponse.Member m : pool.members()) {
            PoolResponse sub = m.memberPool() != null ? byName.get(m.memberPool()) : null;
            if (sub != null) walk(sub, c.get(key(m)), seen, totals, byName, cutsOf, retired, held);
        }
    }

    private static Map<String, Long> cuts(PoolResponse pool, long pot, Set<String> retired, Set<String> held) {
        Map<String, Long> out = new LinkedHashMap<>();
        if (!pool.members().isEmpty() && pool.members().stream().allMatch(m -> isRetired(m, retired))) return out;
        int of = 0;
        for (PoolResponse.Member m : pool.members()) of += shareOf(m, retired, held);
        long total = 0;
        String smallestId = null;
        long smallestCut = 0;
        String lastShared = null;
        for (PoolResponse.Member m : pool.members()) {
            String key = key(m);
            int share = shareOf(m, retired, held);
            long cut = share == 0 ? 0 : cutOf(pot, share, of);
            out.put(key, cut);
            total += cut;
            if (share > 0) lastShared = key;
            if (cut != 0 && (smallestId == null || cut <= smallestCut)) {
                smallestId = key;
                smallestCut = cut;
            }
        }
        String to = smallestId != null ? smallestId : lastShared;
        if (to != null) out.put(to, out.get(to) + pot - total);
        return out;
    }

    private static int shareOf(PoolResponse.Member m, Set<String> retired, Set<String> held) {
        return isRetired(m, retired) || (m.personId() != null && held.contains(m.personId())) ? 0
                : shareCents(m.share());
    }

    private static long cutOf(long pot, int share, int of) {
        BigInteger d = BigInteger.valueOf(of);
        BigInteger n = BigInteger.valueOf(pot).multiply(BigInteger.valueOf(share));
        BigInteger[] qr = n.divideAndRemainder(d);
        BigInteger q = qr[0];
        int cmp = qr[1].shiftLeft(1).compareTo(d);
        if (cmp > 0 || (cmp == 0 && q.testBit(0))) q = q.add(BigInteger.ONE);
        return q.longValue();
    }

    private static boolean isRetired(PoolResponse.Member m, Set<String> retired) {
        return m.personId() != null && retired.contains(m.personId());
    }

    private static String key(PoolResponse.Member m) {
        return m.memberPool() != null ? "pool:" + m.memberPool() : (m.personId() == null ? "" : m.personId());
    }

    /** A share percent written with at most two decimals, as hundredths (0 when not one). */
    private static int shareCents(String share) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{1,3})(?:\\.(\\d{1,2}))?$")
                .matcher(share == null ? "" : share.trim());
        if (!m.matches()) return 0;
        String dec = m.group(2) == null ? "" : m.group(2);
        while (dec.length() < 2) dec += "0";
        return Integer.parseInt(m.group(1)) * 100 + Integer.parseInt(dec);
    }

    /** A pool with only the members whose dates include the day. */
    private static PoolResponse current(PoolResponse pool, LocalDate today) {
        if (today == null) return pool;
        String day = today.toString();
        List<PoolResponse.Member> in = new ArrayList<>();
        for (PoolResponse.Member m : pool.members()) {
            if ((m.from() == null || m.from().isEmpty() || m.from().compareTo(day) <= 0)
                    && (m.to() == null || m.to().isEmpty() || day.compareTo(m.to()) <= 0)) in.add(m);
        }
        return new PoolResponse(pool.name(), in);
    }
}
