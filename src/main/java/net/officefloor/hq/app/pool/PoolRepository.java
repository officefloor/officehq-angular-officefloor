package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

/** Data access for the pools on a sheet and their members. */
@Repository
public class PoolRepository {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final JdbcTemplate jdbc;

    public PoolRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A name as it is compared for repeats: ignoring case. */
    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    public boolean exists(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name_key = ?",
                Integer.class, sheetId, key(name));
        return n != null && n > 0;
    }

    /** The pool's name, or null when the sheet has no such pool. */
    public String poolName(String sheetId, long poolId) {
        List<String> names = jdbc.queryForList("SELECT name FROM pool WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, poolId);
        return names.isEmpty() ? null : names.get(0);
    }

    /** The person's name, or null when the sheet has no such person. */
    public String personName(String sheetId, long personId) {
        List<String> names = jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, personId);
        return names.isEmpty() ? null : names.get(0);
    }

    public boolean isMember(long poolId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE pool_id = ? AND person_id = ?",
                Integer.class, poolId, personId);
        return n != null && n > 0;
    }

    public void add(String sheetId, String name, String by) {
        jdbc.update("INSERT INTO pool (sheet_id, name, name_key, added_by, added_on)"
                + " VALUES (?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?))", sheetId, name, key(name), by, sheetId);
    }

    public void addMember(long poolId, Long personId, Long memberPoolId, BigDecimal share, LocalDate from,
            LocalDate to, String by) {
        jdbc.update("INSERT INTO pool_member (pool_id, person_id, member_pool_id, share, from_date, to_date, added_by,"
                + " added_on) VALUES (?, ?, ?, ?, ?, ?, ?,"
                + " (SELECT s.today FROM pool o JOIN sheet s ON s.id = o.sheet_id WHERE o.id = ?))",
                poolId, personId, memberPoolId, share, from == null ? null : Date.valueOf(from),
                to == null ? null : Date.valueOf(to), by, poolId);
    }

    /** Whether the other pool is a member of this pool already. */
    public boolean isPoolMember(long poolId, long memberPoolId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE pool_id = ? AND member_pool_id = ?",
                Integer.class, poolId, memberPoolId);
        return n != null && n > 0;
    }

    /** The id of the pool the given pool is a member of, or null when it is a member of none. */
    public Long parentPool(long poolId) {
        List<Long> found = jdbc.queryForList("SELECT pool_id FROM pool_member WHERE member_pool_id = ?", Long.class,
                poolId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The ids of the pools that are members of the given pool. */
    public List<Long> childPools(long poolId) {
        return jdbc.queryForList("SELECT member_pool_id FROM pool_member WHERE pool_id = ? AND member_pool_id IS NOT NULL",
                Long.class, poolId);
    }

    /**
     * The pools on the sheet in the order added, each with its members in the order added. A pool that is
     * a member of none shares out the sheet's pot; a pool that is a member of another shares out its cut
     * there (none when the pool above is unbalanced or has no pot itself).
     */
    public List<PoolResponse> list(String sheetId) {
        return list(sheetId, null);
    }

    /**
     * As above, with the as-of date (null for none) standing in for the sheet's today in which dated
     * memberships and holds are in force; with a date, the sheet as it stood at the end of that day (only
     * the pools, memberships, crews, retirements and holds made by then).
     */
    public List<PoolResponse> list(String sheetId, java.time.LocalDate asOf) {
        Date day = asOf == null ? null : Date.valueOf(asOf);
        List<PoolResponse> now = build(sheetId, day, day != null);
        // each period whose to-date is on or before the sheet's today: the cuts as they stood at its end
        List<String> names = new ArrayList<>();
        List<Map<Long, Map<String, String>>> past = new ArrayList<>();
        List<Date> ends = new ArrayList<>();
        // a period closed (or soft-closed) by then shows the cuts fixed when it was closed, whatever its to-date
        List<Long> fixedIds = new ArrayList<>();
        jdbc.query("SELECT p.name, p.to_date, p.id, CASE WHEN p.closed AND EXISTS (SELECT 1 FROM period_pool_cut f"
                + " WHERE f.period_id = p.id AND (CAST(? AS DATE) IS NULL OR f.made_on <= CAST(? AS DATE))) THEN 1 ELSE 0 END"
                + " FROM period p JOIN sheet s ON s.id = p.sheet_id WHERE p.sheet_id = ?"
                + " AND (p.to_date <= COALESCE(CAST(? AS DATE), s.today) OR (p.closed AND EXISTS (SELECT 1 FROM period_pool_cut f"
                + " WHERE f.period_id = p.id AND (CAST(? AS DATE) IS NULL OR f.made_on <= CAST(? AS DATE)))))"
                + " AND (CAST(? AS DATE) IS NULL OR p.added_on <= CAST(? AS DATE)) ORDER BY p.from_date, p.id",
                (RowCallbackHandler) rs -> {
                    names.add(rs.getString(1));
                    ends.add(rs.getDate(2));
                    fixedIds.add(rs.getInt(4) == 1 ? rs.getLong(3) : null);
                }, day, day, sheetId, day, day, day, day, day);
        for (int e = 0; e < ends.size(); e++) {
            Date end = ends.get(e);
            if (fixedIds.get(e) != null) {
                past.add(fixedCuts(fixedIds.get(e)));
                continue;
            }
            Map<Long, Map<String, String>> cuts = new HashMap<>();
            for (PoolResponse p : build(sheetId, end, true)) {
                Map<String, String> byMember = new HashMap<>();
                for (PoolResponse.Member m : p.members()) byMember.put(memberKey(m), m.cut());
                cuts.put(p.id(), byMember);
            }
            past.add(cuts);
        }
        List<PoolResponse> out = new ArrayList<>();
        for (PoolResponse p : now) {
            List<PoolResponse.Member> members = new ArrayList<>();
            for (PoolResponse.Member m : p.members()) {
                List<PoolResponse.PeriodCut> periods = new ArrayList<>();
                for (int i = 0; i < names.size(); i++) {
                    String cut = past.get(i).getOrDefault(p.id(), Map.of()).get(memberKey(m));
                    periods.add(new PoolResponse.PeriodCut(names.get(i), cut == null ? "" : cut));
                }
                members.add(m.withPeriods(periods));
            }
            out.add(new PoolResponse(p.id(), p.name(), p.totalShare(), p.balanced(), members, p.crew()));
        }
        return out;
    }

    /** The cuts fixed for a closed period: by pool, then by member key. */
    private Map<Long, Map<String, String>> fixedCuts(long periodId) {
        Map<Long, Map<String, String>> cuts = new HashMap<>();
        jdbc.query("SELECT pool_id, member_key, cut FROM period_pool_cut WHERE period_id = ?",
                (RowCallbackHandler) rs -> cuts.computeIfAbsent(rs.getLong(1), k -> new HashMap<>())
                        .put(rs.getString(2), rs.getString(3)), periodId);
        return cuts;
    }

    /**
     * Fixes every pool member's cut for the period as it stands now (the cut shown on the sheet's today),
     * replacing any fixed before; the day is the sheet's today of the close.
     */
    public void fixCuts(String sheetId, long periodId) {
        jdbc.update("DELETE FROM period_pool_cut WHERE period_id = ?", periodId);
        Date today = jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        if (today == null) today = Date.valueOf(LocalDate.now());
        for (PoolResponse p : build(sheetId, null, false)) {
            for (PoolResponse.Member m : p.members()) {
                jdbc.update("INSERT INTO period_pool_cut (period_id, pool_id, member_key, cut, made_on) VALUES (?, ?, ?, ?, ?)",
                        periodId, p.id(), memberKey(m), m.cut() == null ? "" : m.cut(), today);
            }
        }
    }

    /** Drops the cuts fixed for the period, so they are live again. */
    public void unfixCuts(long periodId) {
        jdbc.update("DELETE FROM period_pool_cut WHERE period_id = ?", periodId);
    }

    /** A member's key within its pool: the person, or the member pool. */
    /**
     * Each person's cut total on the day (null: the sheet's today): their cuts across every pool they are in,
     * a blank cut adding nothing; a person with no cut is absent.
     */
    public Map<Long, BigDecimal> cutTotals(String sheetId, java.time.LocalDate asOf) {
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (PoolResponse p : build(sheetId, asOf == null ? null : Date.valueOf(asOf), asOf != null)) {
            for (PoolResponse.Member m : p.members()) {
                if (m.personId() == null || m.cut() == null || m.cut().isEmpty()) continue;
                totals.merge(m.personId(), new BigDecimal(m.cut()), BigDecimal::add);
            }
        }
        return totals;
    }

    private static String memberKey(PoolResponse.Member m) {
        return m.memberPoolId() != null ? "pool:" + m.memberPoolId() : "person:" + m.personId();
    }

    /**
     * The pools with their cuts on the day (null: the sheet's today). With history set, the sheet as it
     * stood at the end of that day: only the pools, memberships, crews, retirements and holds made by then,
     * and the pot as saved by then.
     */
    private List<PoolResponse> build(String sheetId, Date day, boolean history) {
        Date made = history ? day : null;
        Map<Long, String> pools = new LinkedHashMap<>();
        jdbc.query("SELECT id, name FROM pool WHERE sheet_id = ? AND (CAST(? AS DATE) IS NULL OR added_on <= CAST(? AS DATE))"
                + " ORDER BY id",
                (RowCallbackHandler) rs -> {
                    pools.put(rs.getLong(1), rs.getString(2));
                }, sheetId, made, made);
        Map<Long, List<PoolResponse.Member>> members = new LinkedHashMap<>();
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        Map<Long, Long> parents = new HashMap<>();
        jdbc.query("SELECT m.pool_id, m.person_id, p.name, m.share,"
                + " CASE WHEN CAST(? AS DATE) IS NULL THEN p.retired_from ELSE (SELECT r.retired_from FROM person_retire_log r"
                + " WHERE r.person_id = p.id AND r.made_on <= CAST(? AS DATE) ORDER BY r.id DESC FETCH FIRST 1 ROW ONLY) END,"
                + " m.member_pool_id, c.name,"
                + " m.from_date, m.to_date,"
                + " CASE WHEN (m.from_date IS NULL OR m.from_date <= COALESCE(CAST(? AS DATE), s.today))"
                + " AND (m.to_date IS NULL OR m.to_date >= COALESCE(CAST(? AS DATE), s.today))"
                + " THEN 1 ELSE 0 END"
                + " FROM pool_member m JOIN pool o ON o.id = m.pool_id JOIN sheet s ON s.id = o.sheet_id"
                + " LEFT JOIN person p ON p.id = m.person_id LEFT JOIN pool c ON c.id = m.member_pool_id"
                + " WHERE o.sheet_id = ? AND (CAST(? AS DATE) IS NULL OR (m.added_on <= CAST(? AS DATE)"
                + " AND o.added_on <= CAST(? AS DATE))) ORDER BY m.id",
                (RowCallbackHandler) rs -> {
                    long poolId = rs.getLong(1);
                    BigDecimal share = rs.getBigDecimal(4).setScale(2, RoundingMode.HALF_UP);
                    Date fromDate = rs.getDate(8);
                    Date toDate = rs.getDate(9);
                    String from = fromDate == null ? "" : fromDate.toLocalDate().toString();
                    String to = toDate == null ? "" : toDate.toLocalDate().toString();
                    boolean current = rs.getInt(10) == 1;
                    long memberPool = rs.getLong(6);
                    PoolResponse.Member member;
                    boolean retired;
                    if (rs.wasNull()) {
                        retired = rs.getDate(5) != null;
                        member = new PoolResponse.Member(rs.getLong(2), rs.getString(3), share.toPlainString(),
                                retired, "", null, from, to, current);
                    } else {
                        retired = false;
                        parents.put(memberPool, poolId);
                        member = new PoolResponse.Member(null, rs.getString(7), share.toPlainString(), false, "",
                                memberPool, from, to, current);
                    }
                    members.computeIfAbsent(poolId, k -> new ArrayList<>()).add(member);
                    if (current) totals.merge(poolId, share, BigDecimal::add);
                }, made, made, day, day, sheetId, made, made, made);
        Set<Long> crewPools = addCrews(sheetId, made, pools, members, totals);
        BigDecimal sheetPot = pot(sheetId, day);
        Set<Long> held = heldToday(sheetId, day, made);
        Map<Long, PoolResponse> shown = new HashMap<>();
        for (Long id : pools.keySet()) {
            if (!parents.containsKey(id)) show(id, sheetPot, pools, members, totals, held, shown, 0);
        }
        // A pool caught in a loop of memberships (never made by the app) still shows, with no pot.
        for (Long id : pools.keySet()) {
            if (!shown.containsKey(id)) show(id, null, pools, members, totals, held, shown, 0);
        }
        List<PoolResponse> out = new ArrayList<>();
        for (Long id : pools.keySet()) {
            PoolResponse p = shown.get(id);
            out.add(crewPools.contains(id) ? p.asCrew() : p);
        }
        return out;
    }

    /**
     * Adds each crew on the sheet as a pool, after the pools and in the order the crews were added, under a
     * negative id (minus the crew's id): its lead then its members in the order added, at equal shares of
     * 100.00 (to the hundredth, rounded down) with the remainder on the first (the lead, when the crew still
     * has one); every membership current.
     * Returns the ids given to the crews.
     */
    private Set<Long> addCrews(String sheetId, Date made, Map<Long, String> pools, Map<Long, List<PoolResponse.Member>> members,
            Map<Long, BigDecimal> totals) {
        record Person(long id, String name, boolean retired) {
        }
        Map<Long, String> crews = new LinkedHashMap<>();
        Map<Long, List<Person>> people = new LinkedHashMap<>();
        String retiredFrom = " CASE WHEN CAST(? AS DATE) IS NULL THEN p.retired_from ELSE (SELECT r.retired_from"
                + " FROM person_retire_log r WHERE r.person_id = p.id AND r.made_on <= CAST(? AS DATE)"
                + " ORDER BY r.id DESC FETCH FIRST 1 ROW ONLY) END";
        jdbc.query("SELECT c.id, c.name, p.id, p.name," + retiredFrom + " FROM crew c LEFT JOIN person p ON p.id = c.lead_id"
                + " WHERE c.sheet_id = ? AND (CAST(? AS DATE) IS NULL OR c.added_on <= CAST(? AS DATE)) ORDER BY c.id",
                (RowCallbackHandler) rs -> {
                    crews.put(rs.getLong(1), rs.getString(2));
                    List<Person> list = people.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>());
                    long lead = rs.getLong(3);
                    if (!rs.wasNull()) list.add(new Person(lead, rs.getString(4), rs.getDate(5) != null));
                }, made, made, sheetId, made, made);
        jdbc.query("SELECT m.crew_id, p.id, p.name," + retiredFrom + " FROM crew_member m JOIN crew c ON c.id = m.crew_id"
                + " JOIN person p ON p.id = m.person_id WHERE c.sheet_id = ?"
                + " AND (CAST(? AS DATE) IS NULL OR m.added_on <= CAST(? AS DATE)) ORDER BY m.id",
                (RowCallbackHandler) rs -> {
                    List<Person> list = people.get(rs.getLong(1));
                    if (list != null) list.add(new Person(rs.getLong(2), rs.getString(3), rs.getDate(4) != null));
                }, made, made, sheetId, made, made);
        Set<Long> ids = new HashSet<>();
        for (Map.Entry<Long, String> crew : crews.entrySet()) {
            long id = -crew.getKey();
            List<Person> list = people.get(crew.getKey());
            long n = list.size();
            if (n == 0) {
                // a crew with no lead and no members: nothing to share out
                pools.put(id, crew.getValue());
                members.put(id, new ArrayList<>());
                totals.put(id, BigDecimal.ZERO);
                ids.add(id);
                continue;
            }
            long each = 10000 / n;
            long lead = 10000 - each * (n - 1);
            List<PoolResponse.Member> out = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) {
                Person p = list.get(i);
                String share = BigDecimal.valueOf(i == 0 ? lead : each, 2).toPlainString();
                out.add(new PoolResponse.Member(p.id(), p.name(), share, p.retired(), "", null, "", "", true));
            }
            pools.put(id, crew.getValue());
            members.put(id, out);
            totals.put(id, HUNDRED);
            ids.add(id);
        }
        return ids;
    }

    /** Whether the sheet has a crew with the name (compared ignoring case). */
    public boolean crewExists(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name_key = ?",
                Integer.class, sheetId, key(name));
        return n != null && n > 0;
    }

    /** Shares out the pool's pot among its members, then each member pool's cut among its own members. */
    private static void show(long id, BigDecimal pot, Map<Long, String> pools,
            Map<Long, List<PoolResponse.Member>> members, Map<Long, BigDecimal> totals, Set<Long> held,
            Map<Long, PoolResponse> shown, int depth) {
        if (shown.containsKey(id) || depth > 10) return;
        BigDecimal total = totals.getOrDefault(id, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        boolean balanced = total.compareTo(HUNDRED) == 0;
        List<PoolResponse.Member> list = members.getOrDefault(id, List.of());
        List<PoolResponse.Member> withCuts = balanced && pot != null ? cuts(pot, list, held) : list;
        shown.put(id, new PoolResponse(id, pools.get(id), total.toPlainString(), balanced, withCuts));
        for (PoolResponse.Member m : withCuts) {
            if (m.memberPoolId() != null && pools.containsKey(m.memberPoolId())) {
                BigDecimal cut = m.cut().isEmpty() ? null : new BigDecimal(m.cut());
                show(m.memberPoolId(), cut, pools, members, totals, held, shown, depth + 1);
            }
        }
    }

    /** The sheet's pot (two decimals), or null when it has none; as saved by the as-of date when one is given. */
    private BigDecimal pot(String sheetId, Date asOf) {
        List<String> found = asOf == null
                ? jdbc.queryForList("SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = 'pot'",
                        String.class, sheetId)
                : jdbc.queryForList("SELECT setting_value FROM sheet_setting_log WHERE sheet_id = ? AND setting_key = 'pot'"
                        + " AND made_on <= ? ORDER BY id DESC FETCH FIRST 1 ROW ONLY", String.class, sheetId, asOf);
        String v = found.isEmpty() || found.get(0) == null ? "" : found.get(0).trim();
        return v.isEmpty() ? null : new BigDecimal(v).setScale(2, RoundingMode.HALF_UP);
    }

    /** The people on the sheet with a hold in force on its today (a hold whose dates include today). */
    private Set<Long> heldToday(String sheetId, Date asOf, Date made) {
        return new HashSet<>(jdbc.queryForList("SELECT DISTINCT h.person_id FROM person_hold h JOIN sheet s ON s.id = h.sheet_id"
                + " WHERE h.sheet_id = ? AND h.from_date <= COALESCE(CAST(? AS DATE), s.today)"
                + " AND (h.to_date IS NULL OR h.to_date >= COALESCE(CAST(? AS DATE), s.today))"
                + " AND (CAST(? AS DATE) IS NULL OR h.made_on <= CAST(? AS DATE))",
                Long.class, sheetId, asOf, asOf, made, made));
    }

    /**
     * Each member's cut of the pot. A retired member, or a person with a hold in force on the sheet's
     * today, is left out of the cuts and cuts 0.00, their share spread over the other members in
     * proportion to theirs; every other member (one with a cut) gets the pot times their share over the
     * shares of the members with a cut added up, half to even to two decimals. The remainder goes to the
     * member with the smallest non-zero cut, the latest added on a tie (a member with no cut gets none);
     * when no member has a non-zero cut it goes to the last added member with a share, so the cuts total
     * the pot.
     * When every member is retired, the pool shows no cuts (each stays blank); otherwise, when no member
     * is left with a cut (all held, or held and retired), each cuts 0.00. A member whose dates do not include the sheet's
     * today is left out entirely: their cut stays blank.
     */
    private static List<PoolResponse.Member> cuts(BigDecimal pot, List<PoolResponse.Member> members, Set<Long> held) {
        boolean[] cutting = new boolean[members.size()];
        BigDecimal shares = BigDecimal.ZERO;
        for (int i = 0; i < members.size(); i++) {
            PoolResponse.Member m = members.get(i);
            cutting[i] = m.current() && !m.retired() && (m.personId() == null || !held.contains(m.personId()));
            if (cutting[i]) shares = shares.add(new BigDecimal(m.share()));
        }
        List<BigDecimal> cuts = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;
        int smallest = -1;
        BigDecimal smallestCut = null;
        int lastShared = -1;
        boolean any = shares.signum() > 0;
        boolean allRetired = true;
        boolean anyCurrent = false;
        for (PoolResponse.Member m : members) {
            if (!m.current()) continue;
            anyCurrent = true;
            if (!m.retired()) allRetired = false;
        }
        if (anyCurrent && allRetired) return members;
        for (int i = 0; i < members.size(); i++) {
            BigDecimal cut = BigDecimal.ZERO.setScale(2);
            if (any && cutting[i]) {
                BigDecimal share = new BigDecimal(members.get(i).share());
                cut = pot.multiply(share).divide(shares, 2, RoundingMode.HALF_EVEN);
                if (share.signum() > 0) lastShared = i;
                if (cut.signum() != 0 && (smallestCut == null || cut.compareTo(smallestCut) <= 0)) {
                    smallest = i;
                    smallestCut = cut;
                }
            }
            cuts.add(cut);
            sum = sum.add(cut);
        }
        int to = smallest >= 0 ? smallest : lastShared;
        if (to >= 0) cuts.set(to, cuts.get(to).add(pot.subtract(sum)));
        List<PoolResponse.Member> out = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            PoolResponse.Member m = members.get(i);
            out.add(m.current() ? m.withCut(cuts.get(i).toPlainString()) : m);
        }
        return out;
    }

    /**
     * Moves every pool membership of one person to another: where the other is a member already, the
     * share is added to theirs.
     */
    public void moveMembers(long fromPersonId, long toPersonId) {
        jdbc.update("UPDATE pool_member t SET share = share + (SELECT f.share FROM pool_member f WHERE f.pool_id = t.pool_id"
                + " AND f.person_id = ?) WHERE t.person_id = ? AND EXISTS (SELECT 1 FROM pool_member f WHERE f.pool_id = t.pool_id"
                + " AND f.person_id = ?)", fromPersonId, toPersonId, fromPersonId);
        jdbc.update("DELETE FROM pool_member WHERE person_id = ? AND pool_id IN (SELECT pool_id FROM pool_member WHERE person_id = ?)",
                fromPersonId, toPersonId);
        jdbc.update("UPDATE pool_member SET person_id = ? WHERE person_id = ?", toPersonId, fromPersonId);
    }
}
