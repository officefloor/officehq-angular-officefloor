package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's pools and their members. */
@Repository
public class PoolStore {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final JdbcTemplate jdbc;

    public PoolStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's pools in the order added, each with its members in the order added and its totals.
     *  A pool that is a member of none splits the sheet's pot; a member pool splits its cut in the
     *  pool above (none when that pool is unbalanced or has no pot itself). A pool whose every current
     *  member is retired shows no cuts. */
    public List<Pool> list(String sheetId) {
        return list(sheetId, null);
    }

    /** The sheet's pools as {@link #list(String)}, with membership dates and holds judged on
     *  {@code on} (the as-of date shown) instead of the sheet's today; null for the sheet's today. */
    public List<Pool> list(String sheetId, java.time.LocalDate on) {
        return list(sheetId, on, pot(sheetId));
    }

    /** A pool's member as stored: the pool's name, the person (id, name, whether retired) or the member
     *  pool's name, the share (two decimals) and the membership's dates (yyyy-mm-dd; null when open). */
    public record MemberData(String pool, long personId, String name, boolean retired, String memberPool,
            String share, String from, String to) implements java.io.Serializable {
    }

    /** A crew as stored: its name and its people (lead first, then members in the order added), each
     *  as {id, name, retired}. */
    public record CrewData(String name, List<MemberData> people) implements java.io.Serializable {
    }

    /** The sheet's pools and crews as stored, without cuts: what the sheet's history keeps. */
    public record PoolData(List<String> pools, List<MemberData> members, List<CrewData> crews)
            implements java.io.Serializable {

        public static PoolData empty() {
            return new PoolData(List.of(), List.of(), List.of());
        }
    }

    /** The sheet's pools as {@link #list(String, java.time.LocalDate)}, split from {@code sheetPot}
     *  (two decimals; null for none) in place of the pot set now: the pot as it stood on the as-of date. */
    public List<Pool> list(String sheetId, java.time.LocalDate on, BigDecimal sheetPot) {
        List<java.time.LocalDate> todays = jdbc.query("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getObject(1, java.time.LocalDate.class), sheetId);
        java.time.LocalDate today = on != null ? on : todays.isEmpty() ? null : net.officefloor.hq.app.preview.PreviewDate.or(todays.get(0));
        return compute(data(sheetId), today, sheetPot, held(sheetId, today));
    }

    /** The sheet's pools and crews as stored now. */
    public PoolData data(String sheetId) {
        List<String> names = jdbc.queryForList("SELECT name FROM pool WHERE sheet_id = ? ORDER BY id", String.class,
                sheetId);
        List<MemberData> members = new ArrayList<>();
        jdbc.query("SELECT o.name, p.id, p.name, m.share, p.retired_from, s.name, m.from_date, m.to_date"
                + " FROM pool_member m JOIN pool o ON o.id = m.pool_id"
                + " LEFT JOIN person p ON p.id = m.person_id LEFT JOIN pool s ON s.id = m.member_pool_id"
                + " WHERE o.sheet_id = ? ORDER BY m.id", rs -> {
                    String share = rs.getBigDecimal(4).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
                    java.time.LocalDate from = rs.getObject(7, java.time.LocalDate.class);
                    java.time.LocalDate to = rs.getObject(8, java.time.LocalDate.class);
                    String f = from == null ? null : from.toString();
                    String t = to == null ? null : to.toString();
                    String sub = rs.getString(6);
                    if (sub == null) {
                        members.add(new MemberData(rs.getString(1), rs.getLong(2), rs.getString(3),
                                rs.getDate(5) != null, null, share, f, t));
                    } else {
                        members.add(new MemberData(rs.getString(1), 0, sub, false, sub, share, f, t));
                    }
                }, sheetId);
        Map<Long, String> crewNames = new LinkedHashMap<>();
        Map<Long, List<MemberData>> people = new LinkedHashMap<>();
        jdbc.query("SELECT c.id, c.name, p.id, p.name, p.retired_from FROM crew c"
                + " LEFT JOIN person p ON p.id = c.lead_id WHERE c.sheet_id = ? ORDER BY c.id", rs -> {
                    long id = rs.getLong(1);
                    crewNames.put(id, rs.getString(2));
                    List<MemberData> list = people.computeIfAbsent(id, k -> new ArrayList<>());
                    if (rs.getString(4) != null)
                        list.add(new MemberData(rs.getString(2), rs.getLong(3), rs.getString(4), rs.getDate(5) != null,
                                null, null, null, null));
                }, sheetId);
        jdbc.query("SELECT m.crew_id, p.id, p.name, p.retired_from FROM crew_member m"
                + " JOIN crew c ON c.id = m.crew_id JOIN person p ON p.id = m.person_id"
                + " WHERE c.sheet_id = ? ORDER BY m.id", rs -> {
                    List<MemberData> list = people.get(rs.getLong(1));
                    if (list != null)
                        list.add(new MemberData(crewNames.get(rs.getLong(1)), rs.getLong(2), rs.getString(3),
                                rs.getDate(4) != null, null, null, null, null));
                }, sheetId);
        List<CrewData> crews = new ArrayList<>();
        crewNames.forEach((id, name) -> crews.add(new CrewData(name, List.copyOf(people.get(id)))));
        return new PoolData(List.copyOf(names), List.copyOf(members), List.copyOf(crews));
    }

    /** The pools and crews of {@code data} with their cuts, judged on {@code today} (null: every member
     *  current), split from {@code sheetPot} (null for none), {@code held} the people on a hold then. */
    public static List<Pool> compute(PoolData data, java.time.LocalDate today, BigDecimal sheetPot,
            Set<Long> held) {
        Map<String, List<PoolMember>> members = new LinkedHashMap<>();
        Map<String, String> parent = new HashMap<>();
        for (MemberData d : data.members()) {
            java.time.LocalDate from = d.from() == null ? null : java.time.LocalDate.parse(d.from());
            java.time.LocalDate to = d.to() == null ? null : java.time.LocalDate.parse(d.to());
            boolean current = today == null
                    || ((from == null || !from.isAfter(today)) && (to == null || !to.isBefore(today)));
            PoolMember m;
            if (d.memberPool() == null) {
                m = new PoolMember(d.personId(), d.name(), d.share(), d.retired(), "", null, d.from(), d.to(),
                        current);
            } else {
                parent.put(d.memberPool(), d.pool());
                m = new PoolMember(0, d.memberPool(), d.share(), false, "", d.memberPool(), d.from(), d.to(),
                        current);
            }
            members.computeIfAbsent(d.pool(), k -> new ArrayList<>()).add(m);
        }
        Map<String, String> totals = new HashMap<>();
        Map<String, List<PoolMember>> split = new HashMap<>();
        for (String name : data.pools()) {
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            for (PoolMember m : members.getOrDefault(name, List.of())) {
                if (m.current()) total = total.add(new BigDecimal(m.share()));
            }
            totals.put(name, total.toPlainString());
        }
        List<Pool> out = new ArrayList<>();
        for (String name : data.pools()) {
            List<PoolMember> list = resolve(name, members, parent, totals, sheetPot, held, split);
            boolean balanced = new BigDecimal(totals.get(name)).compareTo(HUNDRED) == 0;
            out.add(new Pool(name, list, totals.get(name), balanced, false));
        }
        out.addAll(crewPools(data.crews(), sheetPot, held));
        return out;
    }

    /** The sheet's crews as pools, in the order added, after the pools: the lead and the members (in
     *  the order added) at equal shares of 100.00 (each 100.00 over their count rounded half to even,
     *  the remainder on the lead), cut from the sheet's pot like a pool that is a member of none. */
    private static List<Pool> crewPools(List<CrewData> crews, BigDecimal sheetPot, Set<Long> held) {
        List<Pool> out = new ArrayList<>();
        for (CrewData crew : crews) {
            List<MemberData> found = crew.people();
            List<PoolMember> list = new ArrayList<>();
            int count = found.size();
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            if (count > 0) {
                BigDecimal each = HUNDRED.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_EVEN);
                BigDecimal first = HUNDRED.subtract(each.multiply(BigDecimal.valueOf(count - 1)));
                for (int i = 0; i < count; i++) {
                    MemberData f = found.get(i);
                    String share = (i == 0 ? first : each).setScale(2).toPlainString();
                    list.add(new PoolMember(f.personId(), f.name(), share, f.retired(), "", null, null, null, true));
                }
                total = HUNDRED;
            }
            boolean balanced = total.compareTo(HUNDRED) == 0;
            boolean anyActive = false;
            for (PoolMember m : list) if (!m.retired()) anyActive = true;
            if (balanced && sheetPot != null && anyActive) list = cuts(list, sheetPot, held);
            out.add(new Pool(crew.name(), list, total.toPlainString(), balanced, true));
        }
        return out;
    }

    /** Whether the sheet has a crew by that name. */
    public boolean isCrew(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        return n != null && n > 0;
    }

    /** The pool's members with their cuts, resolving the pools above it first. */
    private static List<PoolMember> resolve(String id, Map<String, List<PoolMember>> members,
            Map<String, String> parent, Map<String, String> totals, BigDecimal sheetPot, Set<Long> held,
            Map<String, List<PoolMember>> split) {
        List<PoolMember> done = split.get(id);
        if (done != null) return done;
        List<PoolMember> list = members.getOrDefault(id, List.of());
        split.put(id, list); // guards against a stored cycle
        BigDecimal pot = sheetPot;
        String above = parent.get(id);
        if (above != null && totals.containsKey(above)) {
            pot = null;
            for (PoolMember m : resolve(above, members, parent, totals, sheetPot, held, split)) {
                if (id.equals(m.pool()) && !m.cut().isEmpty()) pot = new BigDecimal(m.cut());
            }
        }
        boolean balanced = new BigDecimal(totals.get(id)).compareTo(HUNDRED) == 0;
        boolean anyActive = false;
        for (PoolMember m : list) if (m.current() && !m.retired()) anyActive = true;
        List<PoolMember> result = balanced && pot != null && anyActive ? cuts(list, pot, held) : list;
        split.put(id, result);
        return result;
    }

    /** The sheet's pot (two decimals); null when none. */
    private BigDecimal pot(String sheetId) {
        List<BigDecimal> found = jdbc.query("SELECT pot FROM sheet WHERE id = ?", (rs, i) -> {
            long v = rs.getLong(1);
            return rs.wasNull() ? null : BigDecimal.valueOf(v, 2);
        }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The ids of the sheet's people with a hold in force on {@code day} (the sheet's today, or the
     *  as-of date shown: a hold whose dates include it; an open hold has no end). */
    private Set<Long> held(String sheetId, java.time.LocalDate day) {
        if (day == null) return Set.of();
        return new HashSet<>(jdbc.queryForList("SELECT DISTINCT h.person_id FROM person_hold h"
                + " WHERE h.sheet_id = ? AND h.from_date <= ?"
                + " AND (h.to_date IS NULL OR h.to_date >= ?)", Long.class, sheetId,
                java.sql.Date.valueOf(day), java.sql.Date.valueOf(day)));
    }

    /** Whether the member gets a cut: a current member that is a pool, or a person neither retired nor
     *  on a hold in force. */
    private static boolean getsCut(PoolMember m, Set<Long> held) {
        return m.current() && !m.retired() && (m.pool() != null || !held.contains(m.personId()));
    }

    /** The members of a balanced pool, each with their cut of the pot: the pot times their share over
     *  the shares of the members with a cut added up, rounded half to even to two decimals (a retired
     *  or held member's 0.00, their share spread over the others with a cut in proportion; a member that is not current has no cut at all); the remainder (the pot less the cuts) goes to the member with the
     *  smallest non-zero cut, the latest added on a tie (a member with no cut gets none); with no
     *  non-zero cut it goes to the last member with a share. With no member left with a cut, each has 0.00. */
    private static List<PoolMember> cuts(List<PoolMember> list, BigDecimal pot, Set<Long> held) {
        BigDecimal shares = BigDecimal.ZERO;
        for (PoolMember m : list) if (getsCut(m, held)) shares = shares.add(new BigDecimal(m.share()));
        List<BigDecimal> cuts = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        int smallest = -1;
        int last = -1;
        for (int i = 0; i < list.size(); i++) {
            PoolMember m = list.get(i);
            BigDecimal cut = BigDecimal.ZERO.setScale(2);
            if (getsCut(m, held) && shares.signum() > 0) {
                BigDecimal share = new BigDecimal(m.share());
                cut = pot.multiply(share).divide(shares, 2, RoundingMode.HALF_EVEN);
                if (share.signum() > 0) last = i;
                if (cut.signum() != 0 && (smallest < 0 || cut.compareTo(cuts.get(smallest)) <= 0)) smallest = i;
            }
            cuts.add(cut);
            sum = sum.add(cut);
        }
        int to = smallest >= 0 ? smallest : last;
        if (to >= 0) cuts.set(to, cuts.get(to).add(pot.subtract(sum)));
        List<PoolMember> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            PoolMember m = list.get(i);
            out.add(m.current() ? m.withCut(cuts.get(i).toPlainString()) : m);
        }
        return out;
    }

    /** The pool's id on the sheet; null when there is none by that name. */
    public Long find(String sheetId, String name) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, name);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** Add a pool; false when the sheet already has one by that name. */
    public synchronized boolean add(String sheetId, String name, String user) throws InvalidPoolException {
        if (find(sheetId, name) != null) return false;
        synchronized (CREW_NAMES) {
            if (isCrew(sheetId, name)) throw new InvalidPoolException(name + " is a crew.");
            jdbc.update("INSERT INTO pool (sheet_id, name, added_by) VALUES (?, ?, ?)", sheetId, name, user);
        }
        return true;
    }

    /** Guards pool and crew names together, so a pool and a crew are never added under one name. */
    public static final Object CREW_NAMES = new Object();

    /** Add a person to a pool; false when the person is already in it. */
    public synchronized boolean addMember(long poolId, long personId, BigDecimal share, java.time.LocalDate from,
            java.time.LocalDate to, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE pool_id = ? AND person_id = ?",
                Integer.class, poolId, personId);
        if (n != null && n > 0) return false;
        jdbc.update("INSERT INTO pool_member (pool_id, person_id, share, from_date, to_date, added_by)"
                + " VALUES (?, ?, ?, ?, ?, ?)", poolId, personId, share, from, to, user);
        return true;
    }

    /** Add a pool to a pool; refused when the member is the pool itself, already a member of a pool,
     *  contains the pool through a chain, or the chain would be more than three pools deep. */
    public synchronized void addPoolMember(long poolId, String poolName, long memberId, String memberName,
            BigDecimal share, java.time.LocalDate from, java.time.LocalDate to, String user)
            throws InvalidPoolException {
        if (poolId == memberId) throw new InvalidPoolException("A pool cannot be a member of itself.");
        Map<Long, Long> parent = new HashMap<>();
        Map<Long, List<Long>> children = new HashMap<>();
        jdbc.query("SELECT pool_id, member_pool_id FROM pool_member WHERE member_pool_id IS NOT NULL", rs -> {
            parent.put(rs.getLong(2), rs.getLong(1));
            children.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getLong(2));
        });
        if (parent.containsKey(memberId))
            throw new InvalidPoolException(memberName + " is already a member of a pool.");
        int above = 1;
        for (Long p = poolId; p != null; p = parent.get(p)) {
            if (p == memberId)
                throw new InvalidPoolException(memberName + " contains " + poolName + ", so cannot be in it.");
            if (above > 10) break;
            if (parent.get(p) != null) above++;
        }
        if (above + height(memberId, children, 0) > 3)
            throw new InvalidPoolException("A chain of pools is at most three deep.");
        jdbc.update("INSERT INTO pool_member (pool_id, member_pool_id, share, from_date, to_date, added_by)"
                + " VALUES (?, ?, ?, ?, ?, ?)", poolId, memberId, share, from, to, user);
    }

    /** How many pools deep the chain below and including this pool goes. */
    private static int height(long id, Map<Long, List<Long>> children, int guard) {
        if (guard > 10) return guard;
        int h = 0;
        for (long c : children.getOrDefault(id, List.of())) h = Math.max(h, height(c, children, guard + 1));
        return h + 1;
    }
}
