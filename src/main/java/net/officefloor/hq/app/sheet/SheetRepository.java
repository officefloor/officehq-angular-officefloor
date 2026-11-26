package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets that have been loaded. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    /** The date the sheet is read as of (the as-of view), null when read as it stands now: the parents' rates are
     *  then read as they stood at the end of it. */
    private final LocalDate asOf;

    @org.springframework.beans.factory.annotation.Autowired
    public SheetRepository(JdbcTemplate jdbc) {
        this(jdbc, null);
    }

    public SheetRepository(JdbcTemplate jdbc, LocalDate asOf) {
        this.jdbc = jdbc;
        this.asOf = asOf;
    }

    /** How many levels up a grade's rate is looked for on the parent sheets. */
    static final int PARENT_LEVELS = 3;

    /** The id of the sheet's parent sheet, null when none. */
    public String parent(String sheetId) {
        List<String> p = jdbc.queryForList("SELECT parent_id FROM sheet_parent WHERE child_id = ?", String.class, sheetId);
        return p.isEmpty() ? null : p.get(0);
    }

    /** Name the sheet's parent sheet (null: none). */
    public void setParent(String sheetId, String parentId) {
        jdbc.update("DELETE FROM sheet_parent WHERE child_id = ?", sheetId);
        if (parentId != null) {
            jdbc.update("INSERT INTO sheet_parent (child_id, parent_id) VALUES (?, ?)", sheetId, parentId);
        }
    }

    /** The sheet's ancestors, nearest first (every level, stopping at a repeat). */
    public List<String> ancestors(String sheetId) {
        List<String> chain = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        String p = parent(sheetId);
        while (p != null && seen.add(p)) {
            chain.add(p);
            p = parent(p);
        }
        return chain;
    }

    /** The id of the sheet the sheet was cloned from, null when it is not a clone. */
    public String source(String sheetId) {
        List<String> s = jdbc.queryForList("SELECT source_id FROM sheet_source WHERE clone_id = ?", String.class, sheetId);
        return s.isEmpty() ? null : s.get(0);
    }

    /** Chain the parent sheets' rates (up to three levels up) under the sheet's own, then (for a clone) the rates
     *  of the sheet it was cloned from, with that sheet's own parents and source, and so on. */
    private Rates withParents(String sheetId, Rates own, java.util.function.Function<String, Rates> ratesOf) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        withParents(sheetId, own, ratesOf, seen);
        return own;
    }

    private void withParents(String sheetId, Rates own, java.util.function.Function<String, Rates> ratesOf,
            java.util.Set<String> seen) {
        Rates child = own;
        List<String> chain = ancestors(sheetId);
        for (int i = 0; i < Math.min(PARENT_LEVELS, chain.size()); i++) {
            Rates up = ratesOf.apply(chain.get(i));
            child.inherit(up);
            child = up;
        }
        String source = source(sheetId);
        if (source != null && seen.add(source)) {
            Rates up = ratesOf.apply(source);
            child.inherit(up);
            withParents(source, up, ratesOf, seen);
        }
    }

    /** Ensure the sheet exists, creating it empty (today = the real date) when never loaded before. */
    public void ensure(String id) {
        jdbc.update("INSERT INTO sheet (id, today) SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)",
                id, Date.valueOf(LocalDate.now()), id);
    }

    /** The sheet's today, or null when the sheet does not exist. */
    public LocalDate today(String id) {
        List<Date> dates = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, id);
        return dates.isEmpty() ? null : dates.get(0).toLocalDate();
    }

    /**
     * The figures added up, two decimals; with three or more figures the single highest and the single lowest
     * are left out.
     */
    static BigDecimal trimmedSum(List<BigDecimal> figures) {
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (BigDecimal f : figures) {
            sum = sum.add(f);
        }
        if (figures.size() >= 3) {
            BigDecimal max = figures.stream().max(BigDecimal::compareTo).orElseThrow();
            BigDecimal min = figures.stream().min(BigDecimal::compareTo).orElseThrow();
            sum = sum.subtract(max).subtract(min);
        }
        return sum.setScale(2);
    }

    /**
     * A preview of a grade's rate: how many OPEN and PENDING claims of people on the grade (the one in force on the
     * claim's date) would show a different due were the rate the grade's only one, on every date, and the sum of
     * those differences (new due minus current due; n/a taken as 0). A claim bound by a statement keeps its due, so
     * it never differs. Nothing is written.
     */
    public RatePreview ratePreview(String id, String grade, BigDecimal rate) {
        LocalDate today = today(id);
        if (today == null) {
            return new RatePreview(0, BigDecimal.ZERO.setScale(2).toPlainString());
        }
        Rates rates = rates(id);
        List<StoredPeriod> stored = periods(id);
        Grades grades = grades(id);
        Map<Long, Claim> current = new HashMap<>();
        for (Person p : people(id, rates, today, stored)) {
            for (Claim c : p.claims()) {
                current.put(c.id(), c);
            }
        }
        int count = 0;
        BigDecimal diff = BigDecimal.ZERO.setScale(2);
        for (Person p : people(id, rates.withOnly(grade, rate), today, stored)) {
            for (Claim c : p.claims()) {
                ClaimStatus status = ClaimStatus.valueOf(c.status());
                if (status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
                    continue;
                }
                if (c.stated()) {
                    continue;
                }
                if (!grade.equals(grades.on(p.id(), LocalDate.parse(c.date())))) {
                    continue;
                }
                Claim was = current.get(c.id());
                if (was == null || was.due().equals(c.due())) {
                    continue;
                }
                count++;
                diff = diff.add(amountOf(c.due())).subtract(amountOf(was.due()));
            }
        }
        return new RatePreview(count, diff.setScale(2).toPlainString());
    }

    private static BigDecimal amountOf(String due) {
        return NA.equals(due) ? BigDecimal.ZERO : new BigDecimal(due);
    }

    /** Load the sheet as stored, or null when it does not exist. */
    public Sheet find(String id) {
        return find(id, true);
    }

    /** The ids of the sheets naming the sheet as their parent, in id order. */
    public List<String> children(String sheetId) {
        return jdbc.queryForList("SELECT child_id FROM sheet_parent WHERE parent_id = ? ORDER BY child_id", String.class,
                sheetId);
    }

    /** The sheet's descendants (children, their children and so on; each once, never the sheet itself). */
    public List<String> descendants(String sheetId) {
        List<String> found = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>(List.of(sheetId));
        while (!queue.isEmpty()) {
            for (String child : children(queue.poll())) {
                if (seen.add(child)) {
                    found.add(child);
                    queue.add(child);
                }
            }
        }
        return found;
    }

    /** Load the sheet; with {@code consolidate} its consolidated figures take in its descendants as each shows itself (in the as-of view, each as
     *  rebuilt as of the date). */
    private Sheet find(String id, boolean consolidate) {
        LocalDate today = today(id);
        if (today == null) {
            return null;
        }
        Rates rates = rates(id);
        List<StoredPeriod> stored = periods(id);
        List<Person> people = people(id, rates, today, stored);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        int overdueCount = 0;
        List<BigDecimal> dueFigures = new ArrayList<>();
        List<BigDecimal> overdueFigures = new ArrayList<>();
        List<BigDecimal> settledFigures = new ArrayList<>();
        List<BigDecimal> openFigures = new ArrayList<>();
        BigDecimal aged0to30 = BigDecimal.ZERO.setScale(2);
        BigDecimal aged31to60 = BigDecimal.ZERO.setScale(2);
        BigDecimal aged61 = BigDecimal.ZERO.setScale(2);
        for (Person p : people) {
            // the sheet's age buckets: the people's added up, not trimmed
            aged0to30 = aged0to30.add(new BigDecimal(p.aged0to30()));
            aged31to60 = aged31to60.add(new BigDecimal(p.aged31to60()));
            aged61 = aged61.add(new BigDecimal(p.aged61()));
            settledFigures.add(new BigDecimal(p.settledTotal()));
            openFigures.add(new BigDecimal(p.openTotal()));
            overdueCount += p.overdueCount();
            overdueFigures.add(new BigDecimal(p.overdueTotal()));
            total = total.add(new BigDecimal(p.claimed()));
            if (!NA.equals(p.dueTotal())) {
                dueFigures.add(new BigDecimal(p.dueTotal()));
            }
        }
        BigDecimal dueTotal = trimmedSum(dueFigures);
        BigDecimal classicDueTotal = BigDecimal.ZERO.setScale(2);
        for (BigDecimal f : dueFigures) {
            classicDueTotal = classicDueTotal.add(f); // the classic due-total: everyone's, not trimmed
        }
        BigDecimal overdueTotal = trimmedSum(overdueFigures);
        BigDecimal settledTotal = trimmedSum(settledFigures);
        BigDecimal openTotal = trimmedSum(openFigures);
        List<Pool> sheetPools = withPeriodCuts(id, pools(id, people, pot(id), today, false), people, stored, today);
        BigDecimal cutTotal = trimmedSum(cutFigures(people, sheetPools));
        int fiscalStartMonth = fiscalStartMonth(id);
        List<Period> periods = new ArrayList<>();
        for (StoredPeriod sp : stored) {
            // the period's due-total is always the sum of the people's figures for it
            BigDecimal sum = BigDecimal.ZERO.setScale(2);
            for (Person p : people) {
                for (PeriodDue pd : p.periodDues()) {
                    if (sp.name().equals(pd.period())) {
                        sum = sum.add(new BigDecimal(pd.dueTotal()));
                    }
                }
            }
            BigDecimal classic = sp.closed() && sp.classicTotal() != null ? sp.classicTotal().setScale(2)
                    : classicPeriodDue(people, sp.name());
            periods.add(new Period(sp.name(), sp.from().toString(), sp.to().toString(), sum.toPlainString(),
                    sp.closed(), sp.soft(), FiscalYear.nameOf(sp.from(), fiscalStartMonth),
                    sp.cap() == null ? null : String.valueOf(sp.cap()), classic.toPlainString(), sp.locked(),
                    periodClaimsCount(people, sp.name())));
        }
        // the tree's people: the trim applies once over all of them; matching names or aliases are one person
        List<Person> treePeople = new ArrayList<>(people);
        List<BigDecimal> treeCutFigures = new ArrayList<>(cutFigures(people, sheetPools));
        java.util.Map<String, BigDecimal> gradeDue = new java.util.LinkedHashMap<>();
        for (String g : sheetGrades(id)) {
            gradeDue.put(g, BigDecimal.ZERO.setScale(2));
        }
        java.util.Map<String, Integer> statusCounts = new java.util.LinkedHashMap<>();
        for (ClaimStatus st : ClaimStatus.values()) {
            if (st != ClaimStatus.DELETED) {
                statusCounts.put(st.name(), 0);
            }
        }
        addTreeFigures(people, gradeDue, statusCounts);
        int treeOverdueCount = overdueCountingClaims(people);
        if (consolidate) {
            for (String d : descendants(id)) {
                Sheet child = find(d, false);
                if (child != null) {
                    addTreeFigures(child.people(), gradeDue, statusCounts);
                    treeOverdueCount += overdueCountingClaims(child.people());
                    treePeople.addAll(child.people());
                    treeCutFigures.addAll(cutFigures(child.people(), child.pools()));
                }
            }
        }
        List<BigDecimal> treeDueFigures = new ArrayList<>();
        List<BigDecimal> treeOverdueFigures = new ArrayList<>();
        List<BigDecimal> treeSettledFigures = new ArrayList<>();
        List<BigDecimal> treeOpenFigures = new ArrayList<>();
        for (Person p : treePeople) {
            treeOverdueFigures.add(new BigDecimal(p.overdueTotal()));
            treeSettledFigures.add(new BigDecimal(p.settledTotal()));
            treeOpenFigures.add(new BigDecimal(p.openTotal()));
            if (!NA.equals(p.dueTotal())) {
                treeDueFigures.add(new BigDecimal(p.dueTotal()));
            }
        }
        int consolidatedPeople = distinctPeople(treePeople);
        BigDecimal consolidatedDue = trimmedSum(treeDueFigures);
        BigDecimal consolidatedOverdue = trimmedSum(treeOverdueFigures);
        DatedSettings settings = settings(id);
        BigDecimal clerkLimit = settings.clerkLimit(today);
        BigDecimal cap = settings.cap(today);
        BigDecimal proofThreshold = settings.proofThreshold(today);
        BigDecimal noteThreshold = settings.noteThreshold(today);
        BigDecimal reviewThreshold = settings.reviewThreshold(today);
        return new Sheet(id, today.toString(), people, total.toPlainString(), rates.current(today),
                dueTotal.toPlainString(), rates.all(), periods, roles(id),
                clerkLimit == null ? null : clerkLimit.toPlainString(), settings.floor(today).toPlainString(),
                settings.terms(today), settings.gradeTerms(today), overdueCount, overdueTotal.toPlainString(),
                settings.latePct(today).toPlainString(),
                policyDate(id) == null ? null : policyDate(id).toString(),
                periodNumberingFrom(id) == null ? null : periodNumberingFrom(id).toString(),
                cap == null ? null : cap.toPlainString(),
                proofThreshold == null ? null : proofThreshold.toPlainString(), permissions(id), graceDays(id), watchers(id),
                delegations(id), isArchived(id), noteThreshold == null ? null : noteThreshold.toPlainString(),
                entryDate(id) == null ? null : entryDate(id).toString(), settledTotal.toPlainString(),
                openTotal.toPlainString(), holidays(id).stream().map(LocalDate::toString).toList(),
                settings.gradeGrace(today), tagTotals(id, people),
                voidReasons(id), voidReasonCounts(id), settings.gradeProofThreshold(today), monthTotals(people),
                lastBatch(id), templates(id), sheetPools,
                pot(id) == null ? null : pot(id).toPlainString(), parent(id),
                consolidatedPeople, consolidatedDue.toPlainString(), consolidatedOverdue.toPlainString(), plans(id),
                fiscalStartMonth, alertThreshold(id) == null ? null : alertThreshold(id).toPlainString(),
                settings.roundingText(today), classicDueTotal.toPlainString(),
                reviewThreshold == null ? null : reviewThreshold.toPlainString(), escalateAfter(id), crews(id, people),
                rateCalendar(rates, today), reviewSla(id),
                (int) people.stream().flatMap(p -> p.claims().stream()).filter(Claim::reviewLate).count(),
                proofKinds(id), notes(id), defaultGradeSetting(id), settings.gradeClerkLimit(today),
                aged0to30.toPlainString(), aged31to60.toPlainString(), aged61.toPlainString(),
                gradeDue.entrySet().stream().collect(java.util.stream.Collectors.toMap(java.util.Map.Entry::getKey,
                        e -> e.getValue().toPlainString(), (a, b) -> a, java.util.LinkedHashMap::new)),
                statusCounts, scoreMid(id), scoreHigh(id), scoreLog(id), maxOpen(id), treeOverdueCount, retiredGrades(id),
                sheetGrades(id), pendingSla(id),
                (int) people.stream().flatMap(p -> p.claims().stream()).filter(Claim::pendingLate).count(),
                cutTotal.toPlainString(), trimmedSum(treeSettledFigures).toPlainString(),
                trimmedSum(treeOpenFigures).toPlainString(), trimmedSum(treeCutFigures).toPlainString(),
                policyVersions(id).current(),
                policyVersions(id).list(people.stream().flatMap(p -> p.claims().stream()).toList()));
    }

    /** Each person's cut total (two decimals, 0.00 with none): their cuts across every pool they are a direct member of,
     *  a pool showing no cuts adding nothing; one figure per person, in the people's order. */
    private static List<BigDecimal> cutFigures(List<Person> people, List<Pool> pools) {
        java.util.Map<Long, BigDecimal> cuts = new java.util.HashMap<>();
        for (Pool pool : pools == null ? List.<Pool>of() : pools) {
            for (PoolMember m : pool.members()) {
                if (m.personId() == null || m.pool() != null || m.cut() == null || m.cut().isEmpty()) {
                    continue;
                }
                cuts.merge(m.personId(), new BigDecimal(m.cut()), BigDecimal::add);
            }
        }
        List<BigDecimal> figures = new ArrayList<>();
        for (Person p : people) {
            figures.add(cuts.getOrDefault(p.id(), BigDecimal.ZERO).setScale(2));
        }
        return figures;
    }

    /** How many people there are, counting as one the people whose names or aliases match (as names are compared:
     *  trimmed, ignoring case), also through a chain of matches. */
    static int distinctPeople(List<Person> people) {
        int[] parent = new int[people.size()];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        java.util.Map<String, Integer> byKey = new java.util.HashMap<>();
        int groups = people.size();
        for (int i = 0; i < people.size(); i++) {
            Person p = people.get(i);
            List<String> names = new ArrayList<>();
            names.add(p.name());
            if (p.aliases() != null) {
                names.addAll(p.aliases());
            }
            for (String n : names) {
                if (n == null || n.isBlank()) {
                    continue;
                }
                String key = n.trim().toLowerCase(java.util.Locale.ROOT);
                Integer other = byKey.putIfAbsent(key, i);
                if (other != null) {
                    int a = root(parent, i);
                    int b = root(parent, other);
                    if (a != b) {
                        parent[a] = b;
                        groups--;
                    }
                }
            }
        }
        return groups;
    }

    private static int root(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    /** Adds a sheet's people into the consolidated per-grade due-totals (retired people left out, n/a as nothing) and
     *  its claims into the per-status counts. */
    /** How many of the people's claims are overdue and count. */
    private static int overdueCountingClaims(List<Person> people) {
        return (int) people.stream().flatMap(p -> p.claims().stream()).filter(c -> c.overdue() && c.counting()).count();
    }

    private static void addTreeFigures(List<Person> people, java.util.Map<String, BigDecimal> gradeDue,
            java.util.Map<String, Integer> statusCounts) {
        for (Person p : people) {
            if (!p.retired() && gradeDue.containsKey(p.grade()) && !NA.equals(p.dueTotal())) {
                gradeDue.merge(p.grade(), new BigDecimal(p.dueTotal()), BigDecimal::add);
            }
            for (Claim c : p.claims()) {
                statusCounts.computeIfPresent(c.status(), (k, v) -> v + 1);
            }
        }
    }

    /** For each month of the today's calendar year (yyyy-MM), each grade's rate in force on its first day, by grade; a
     *  grade with none in force that day is left out of that month. */
    private static java.util.Map<String, java.util.Map<String, String>> rateCalendar(Rates rates, LocalDate today) {
        java.util.Map<String, java.util.Map<String, String>> calendar = new java.util.TreeMap<>();
        for (int m = 1; m <= 12; m++) {
            LocalDate first = LocalDate.of(today.getYear(), m, 1);
            java.util.Map<String, String> byGrade = new java.util.TreeMap<>();
            for (Rate r : rates.current(first)) {
                byGrade.put(r.grade(), r.rate());
            }
            calendar.put(first.toString().substring(0, 7), byGrade);
        }
        return calendar;
    }

    /** For every month (yyyy-MM) any claim is dated in (sorted), the due of the counting claims dated in it (n/a skipped). */
    private static Map<String, String> monthTotals(List<Person> people) {
        Map<String, BigDecimal> sums = new java.util.TreeMap<>();
        for (Person p : people) {
            for (Claim c : p.claims()) {
                String month = c.date().substring(0, 7);
                BigDecimal due = !c.counting() || NA.equals(c.due()) ? BigDecimal.ZERO : new BigDecimal(c.due());
                sums.merge(month, due, BigDecimal::add);
            }
        }
        Map<String, String> totals = new java.util.TreeMap<>();
        sums.forEach((month, sum) -> totals.put(month, sum.setScale(2).toPlainString()));
        return totals;
    }

    /** For every tag ever used on the sheet (sorted), the due of the counting claims carrying it, or whose person
     *  carries it, once (n/a skipped). */
    private Map<String, String> tagTotals(String sheetId, List<Person> people) {
        Map<String, BigDecimal> sums = new java.util.TreeMap<>();
        for (String tag : jdbc.queryForList("SELECT tag FROM sheet_tag WHERE sheet_id = ?", String.class, sheetId)) {
            sums.put(tag, BigDecimal.ZERO.setScale(2));
        }
        for (Person p : people) {
            for (Claim c : p.claims()) {
                if (!c.counting() || NA.equals(c.due())) {
                    continue;
                }
                java.util.Set<String> carried = new java.util.TreeSet<>(c.tags());
                carried.addAll(p.tags());
                for (String tag : carried) {
                    sums.merge(tag, new BigDecimal(c.due()), BigDecimal::add);
                }
            }
        }
        Map<String, String> totals = new java.util.TreeMap<>();
        sums.forEach((tag, sum) -> totals.put(tag, sum.setScale(2).toPlainString()));
        return totals;
    }

    /** Stored tags (comma joined; null for none) as a list. */
    private static List<String> storedTags(String stored) {
        return stored == null || stored.isEmpty() ? List.of() : List.of(stored.split(","));
    }

    /** Set a claim's tags (empty: none) and remember each as used on the sheet. */
    public void setClaimTags(String sheetId, long claimId, List<String> tags) {
        jdbc.update("UPDATE claim SET tags = ? WHERE id = ? AND sheet_id = ?",
                tags.isEmpty() ? null : String.join(",", tags), claimId, sheetId);
        for (String tag : tags) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, tag);
        }
    }

    /** Set a person's tags (empty: none) and remember each as used on the sheet. */
    public void setPersonTags(String sheetId, long personId, List<String> tags) {
        jdbc.update("UPDATE person SET tags = ? WHERE id = ? AND sheet_id = ?",
                tags.isEmpty() ? null : String.join(",", tags), personId, sheetId);
        for (String tag : tags) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", sheetId, tag);
        }
    }

    /** Give a claim the tags another claim of the sheet carries. */
    public void copyClaimTags(String sheetId, long fromId, long toId) {
        String stored = jdbc.queryForObject("SELECT tags FROM claim WHERE id = ? AND sheet_id = ?", String.class,
                fromId, sheetId);
        setClaimTags(sheetId, toId, storedTags(stored));
    }

    /** The roles assigned on the sheet, by user name. */
    public List<Role> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_key",
                (rs, n) -> new Role(rs.getString("user_name"), rs.getString("role")), sheetId);
    }

    /** The role a user name acts in on the sheet (case ignored): steward while a steward's delegation to them covers
     *  the sheet's today, else the role assigned to them (clerk unless assigned another). */
    public String role(String sheetId, String user) {
        String stored = storedRole(sheetId, user);
        if (!"steward".equals(stored) && delegator(sheetId, user) != null) {
            return "steward";
        }
        return stored;
    }

    /** The role assigned to a user name on the sheet (case ignored), ignoring delegations: clerk unless assigned another. */
    public String storedRole(String sheetId, String user) {
        List<String> r = jdbc.queryForList("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_key = LOWER(?)",
                String.class, sheetId, user == null ? "" : user.trim());
        return r.isEmpty() ? "clerk" : r.get(0);
    }

    /**
     * The steward a user acts for on the sheet: the delegating steward of the earliest delegation to the user whose
     * range covers the sheet's today and whose steward still holds the role; null when none does, or when the user is
     * a steward in their own right.
     */
    public String delegator(String sheetId, String user) {
        String u = user == null ? "" : user.trim();
        if (u.isEmpty()) {
            return null;
        }
        List<String> by = jdbc.queryForList("SELECT d.delegator FROM sheet_delegation d JOIN sheet s ON s.id = d.sheet_id"
                + " WHERE d.sheet_id = ? AND d.user_key = LOWER(?) AND s.today BETWEEN d.from_date AND d.to_date"
                + " AND EXISTS (SELECT 1 FROM sheet_role r WHERE r.sheet_id = d.sheet_id"
                + " AND r.user_key = d.delegator_key AND r.role = 'steward')"
                + " AND NOT EXISTS (SELECT 1 FROM sheet_role m WHERE m.sheet_id = d.sheet_id"
                + " AND m.user_key = d.user_key AND m.role = 'steward')"
                + " ORDER BY d.id", String.class, sheetId, u);
        return by.isEmpty() ? null : by.get(0);
    }

    /** Record a delegation of the steward role on the sheet. */
    public void addDelegation(String sheetId, String user, String delegator, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, delegator, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                sheetId, user, delegator, Date.valueOf(from), Date.valueOf(to));
    }

    /** The delegations of the steward role made on the sheet, in the order they were made. */
    public List<Delegation> delegations(String sheetId) {
        return jdbc.query("SELECT user_name, delegator, from_date, to_date FROM sheet_delegation WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new Delegation(rs.getString("user_name"), rs.getString("delegator"),
                        rs.getDate("from_date").toLocalDate().toString(), rs.getDate("to_date").toLocalDate().toString()),
                sheetId);
    }

    /** The number of the sheet's last settle batch as text, null when there has been none. */
    public String lastBatch(String sheetId) {
        List<Integer> b = jdbc.queryForList("SELECT last_batch FROM sheet WHERE id = ?", Integer.class, sheetId);
        return b.isEmpty() || b.get(0) == null ? null : String.valueOf(b.get(0));
    }

    /** Start the sheet's next settle batch and mark the claims settled by it with its number; returns the number. */
    public int recordBatch(String sheetId, java.util.Collection<Long> claimIds) {
        jdbc.update("UPDATE sheet SET last_batch = COALESCE(last_batch, 0) + 1 WHERE id = ?", sheetId);
        int batch = jdbc.queryForObject("SELECT last_batch FROM sheet WHERE id = ?", Integer.class, sheetId);
        for (long claimId : claimIds) {
            jdbc.update("UPDATE claim SET batch = ? WHERE id = ? AND sheet_id = ?", batch, claimId, sheetId);
        }
        return batch;
    }

    /** Whether the sheet has been archived (false when it does not exist). */
    public boolean isArchived(String sheetId) {
        List<Boolean> a = jdbc.queryForList("SELECT archived FROM sheet WHERE id = ?", Boolean.class, sheetId);
        return !a.isEmpty() && Boolean.TRUE.equals(a.get(0));
    }

    /** Mark the sheet archived. */
    public void archive(String sheetId) {
        jdbc.update("UPDATE sheet SET archived = TRUE WHERE id = ?", sheetId);
    }

    /** Whether the user's role on the sheet is viewer (who may change nothing). */
    public boolean isViewer(String sheetId, String user) {
        return "viewer".equals(role(sheetId, user == null ? "" : user.trim()));
    }

    /** Assign a role to a user name on the sheet, replacing the one it had. */
    public void setRole(String sheetId, String user, String role) {
        int updated = jdbc.update("UPDATE sheet_role SET user_name = ?, role = ? WHERE sheet_id = ? AND user_key = LOWER(?)",
                user, role, sheetId, user);
        if (updated == 0) {
            jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role) VALUES (?, ?, ?)", sheetId, user, role);
        }
    }

    /** The sheet's dated settings (floor, late percent, terms, grades' terms, clerk limit, cap). */
    public DatedSettings settings(String sheetId) {
        DatedSettings settings = new DatedSettings();
        jdbc.query("SELECT setting_key, from_date, setting_value FROM sheet_setting WHERE sheet_id = ?",
                rs -> {
                    settings.put(rs.getString("setting_key"), rs.getDate("from_date").toLocalDate(),
                            rs.getBigDecimal("setting_value"));
                }, sheetId);
        return settings;
    }

    /** The sheet's policy versions, from the log of its dated settings (every change to a policy setting, in order). */
    public PolicyVersions policyVersions(String sheetId) {
        PolicyVersions versions = new PolicyVersions();
        jdbc.query("SELECT setting_key, from_date, setting_value FROM setting_log WHERE sheet_id = ? ORDER BY id", rs -> {
            String key = rs.getString("setting_key");
            if (PolicyVersions.KEYS.contains(key)) {
                Date from = rs.getDate("from_date");
                versions.add(from == null ? null : from.toLocalDate(), key,
                        PolicyVersions.shown(key, rs.getBigDecimal("setting_value")));
            }
        }, sheetId);
        return versions;
    }

    /** The permission matrix of the sheet: the roles set for each action, by action (an action not set is left out). */
    public Map<String, String> permissions(String sheetId) {
        Map<String, String> out = new java.util.TreeMap<>();
        jdbc.query("SELECT action, roles FROM sheet_permission WHERE sheet_id = ?",
                rs -> {
                    out.put(rs.getString("action"), rs.getString("roles"));
                }, sheetId);
        return out;
    }

    /** Set the roles that may take an action on the sheet; blank or null returns it to the standing rule. */
    public void setPermission(String sheetId, String action, String roles) {
        jdbc.update("DELETE FROM sheet_permission WHERE sheet_id = ? AND action = ?", sheetId, action);
        if (roles != null && !roles.isBlank()) {
            jdbc.update("INSERT INTO sheet_permission (sheet_id, action, roles) VALUES (?, ?, ?)", sheetId, action, roles);
        }
    }

    /** Whether a user (by their role on the sheet) may take an action under the sheet's permission matrix. */
    public boolean allowed(String sheetId, String action, String user) {
        String set = permissions(sheetId).get(action);
        return Permissions.allows(action, set, role(sheetId, user == null ? "" : user.trim()));
    }

    /** Record a dated setting's value (null: none) from a date; a value already recorded from that date is replaced. */
    public void setSetting(String sheetId, String key, LocalDate from, BigDecimal value) {
        int updated = jdbc.update("UPDATE sheet_setting SET setting_value = ? WHERE sheet_id = ? AND setting_key = ?"
                + " AND from_date = ?", value, sheetId, key, Date.valueOf(from));
        if (updated == 0) {
            jdbc.update("INSERT INTO sheet_setting (sheet_id, setting_key, from_date, setting_value) VALUES (?, ?, ?, ?)",
                    sheetId, key, Date.valueOf(from), value);
        }
        jdbc.update("INSERT INTO setting_log (sheet_id, setting_key, from_date, setting_value, made_on) VALUES (?, ?, ?, ?,"
                + " (SELECT today FROM sheet WHERE id = ?))", sheetId, key, Date.valueOf(from), value, sheetId);
    }

    /** The sheet's clerk limit in force on its today, two decimals, or null for no limit. */
    public BigDecimal clerkLimit(String sheetId) {
        LocalDate today = today(sheetId);
        return today == null ? null : settings(sheetId).clerkLimit(today);
    }

    /** The clerk limit for a claim: the one in force on the claim's own date, its person's grade's (grade on the
     *  sheet's today) when set, else the sheet's; null for no limit. */
    public BigDecimal clerkLimitFor(String sheetId, long claimId) {
        LocalDate today = today(sheetId);
        if (today == null) {
            return null;
        }
        Long personId = claimPersonId(sheetId, claimId);
        String grade = personId == null ? null : grades(sheetId).on(personId, today);
        List<Date> dates = jdbc.queryForList("SELECT claim_date FROM claim WHERE id = ? AND sheet_id = ?", Date.class,
                claimId, sheetId);
        LocalDate on = dates.isEmpty() || dates.get(0) == null ? today : dates.get(0).toLocalDate();
        return settings(sheetId).clerkLimitFor(grade, on);
    }

    /**
     * The late charge on a figure due by {@code dueBy} and still unsettled on {@code today}: for each full 30 days
     * overdue, the late percent in force on that boundary date (due-by plus 30, 60, 90 ... days) of the figure plus
     * the charges of the boundaries before it (compounding), each rounded to two decimals by the claim's rounding,
     * added up; a boundary whose percent is 0.00 adds nothing.
     */
    static BigDecimal lateCharge(BigDecimal figure, DatedSettings settings, LocalDate dueBy, LocalDate today,
            RoundingMode mode) {
        long periods = java.time.temporal.ChronoUnit.DAYS.between(dueBy, today) / 30;
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (long k = 1; k <= periods; k++) {
            BigDecimal pct = settings.latePct(dueBy.plusDays(30 * k));
            if (pct.signum() == 0) {
                continue;
            }
            total = total.add(figure.add(total).multiply(pct).divide(BigDecimal.valueOf(100)).setScale(2, mode));
        }
        return total;
    }

    /** The sheet's policy date, or null when blank (then the sheet's today is the policy date). */
    public LocalDate policyDate(String sheetId) {
        List<Date> d = jdbc.queryForList("SELECT policy_date FROM sheet WHERE id = ?", Date.class, sheetId);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    /** The sheet's entry date, or null when off. */
    public LocalDate entryDate(String sheetId) {
        List<Date> d = jdbc.queryForList("SELECT entry_date FROM sheet WHERE id = ?", Date.class, sheetId);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    public void setEntryDate(String sheetId, LocalDate date) {
        jdbc.update("UPDATE sheet SET entry_date = ? WHERE id = ?", date == null ? null : Date.valueOf(date), sheetId);
    }

    /** The default date of a new claim: the entry date while it is set, else the sheet's today (null when the sheet
     *  has none). */
    public LocalDate claimDefaultDate(String sheetId) {
        LocalDate today = today(sheetId);
        if (today == null) {
            return null;
        }
        LocalDate entry = entryDate(sheetId);
        return entry != null ? entry : today;
    }

    /** The sheet's fiscal year start month, 1 to 12 (1 unless set). */
    public int fiscalStartMonth(String sheetId) {
        List<Integer> m = jdbc.queryForList("SELECT fiscal_start_month FROM sheet WHERE id = ?", Integer.class, sheetId);
        return m.isEmpty() || m.get(0) == null ? 1 : m.get(0);
    }

    public void setFiscalStartMonth(String sheetId, int month) {
        jdbc.update("UPDATE sheet SET fiscal_start_month = ? WHERE id = ?", month, sheetId);
    }

    /** The sheet's mid score threshold, or null when blank. */
    public Integer scoreMid(String sheetId) {
        List<Integer> d = jdbc.queryForList("SELECT score_mid FROM sheet WHERE id = ?", Integer.class, sheetId);
        return d.isEmpty() ? null : d.get(0);
    }

    public void setScoreMid(String sheetId, Integer value) {
        jdbc.update("UPDATE sheet SET score_mid = ? WHERE id = ?", value, sheetId);
    }

    /** The sheet's high score threshold, or null when blank. */
    public Integer scoreHigh(String sheetId) {
        List<Integer> d = jdbc.queryForList("SELECT score_high FROM sheet WHERE id = ?", Integer.class, sheetId);
        return d.isEmpty() ? null : d.get(0);
    }

    public void setScoreHigh(String sheetId, Integer value) {
        jdbc.update("UPDATE sheet SET score_high = ? WHERE id = ?", value, sheetId);
    }

    /** Whether the sheet's score log switch is on. */
    public boolean scoreLog(String sheetId) {
        List<Boolean> d = jdbc.queryForList("SELECT score_log FROM sheet WHERE id = ?", Boolean.class, sheetId);
        return !d.isEmpty() && Boolean.TRUE.equals(d.get(0));
    }

    public void setScoreLog(String sheetId, boolean on) {
        jdbc.update("UPDATE sheet SET score_log = ? WHERE id = ?", on, sheetId);
    }

    /** The sheet's escalation gap in days, or null when off. */
    public Integer escalateAfter(String sheetId) {
        List<Integer> d = jdbc.queryForList("SELECT escalate_after FROM sheet WHERE id = ?", Integer.class, sheetId);
        return d.isEmpty() ? null : d.get(0);
    }

    public void setEscalateAfter(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET escalate_after = ? WHERE id = ?", days, sheetId);
    }

    /** The sheet's review SLA in days, or null for none. */
    public Integer reviewSla(String sheetId) {
        List<Integer> d = jdbc.queryForList("SELECT review_sla FROM sheet WHERE id = ?", Integer.class, sheetId);
        return d.isEmpty() ? null : d.get(0);
    }

    public void setReviewSla(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET review_sla = ? WHERE id = ?", days, sheetId);
    }

    /** The sheet's pending SLA in days, or null for none. */
    public Integer pendingSla(String sheetId) {
        List<Integer> d = jdbc.queryForList("SELECT pending_sla FROM sheet WHERE id = ?", Integer.class, sheetId);
        return d.isEmpty() ? null : d.get(0);
    }

    public void setPendingSla(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET pending_sla = ? WHERE id = ?", days, sheetId);
    }

    /** The sheet's maximum of OPEN or PENDING claims per person, or null for none. */
    public Integer maxOpen(String sheetId) {
        List<Integer> d = jdbc.queryForList("SELECT max_open FROM sheet WHERE id = ?", Integer.class, sheetId);
        return d.isEmpty() ? null : d.get(0);
    }

    public void setMaxOpen(String sheetId, Integer max) {
        jdbc.update("UPDATE sheet SET max_open = ? WHERE id = ?", max, sheetId);
    }

    /** How many OPEN or PENDING claims the person of the claim has on the sheet. */
    public int liveClaimsOfPerson(String sheetId, long claimId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim c WHERE c.sheet_id = ? AND c.person_id ="
                + " (SELECT o.person_id FROM claim o WHERE o.id = ? AND o.sheet_id = ?)"
                + " AND c.status IN ('OPEN', 'PENDING')", Integer.class, sheetId, claimId, sheetId);
        return n == null ? 0 : n;
    }

    /** Whether a claim is review-late: REVIEW, a review SLA set, and the day it last went to REVIEW (as its status log
     *  records it) plus the SLA before the sheet's today. */
    private static boolean reviewLate(ClaimStatus status, List<LoggedStatus> log, Integer sla, LocalDate today) {
        return lateIn(ClaimStatus.REVIEW, status, log, sla, today);
    }

    /** Whether a claim is pending-late: PENDING, a pending SLA set, and the day it last went to PENDING (as its status
     *  log records it) plus the SLA before the sheet's today. */
    private static boolean pendingLate(ClaimStatus status, List<LoggedStatus> log, Integer sla, LocalDate today) {
        return lateIn(ClaimStatus.PENDING, status, log, sla, today);
    }

    /** Whether a claim in the given status has stayed in it, since it last went to it, longer than the SLA. */
    private static boolean lateIn(ClaimStatus in, ClaimStatus status, List<LoggedStatus> log, Integer sla, LocalDate today) {
        if (status != in || sla == null) {
            return false;
        }
        LocalDate reviewDay = null;
        for (LoggedStatus l : log) {
            if (l.status() == in) {
                reviewDay = l.on();
            }
        }
        return reviewDay != null && reviewDay.plusDays(sla).isBefore(today);
    }

    /** The claim's last reminded date, or null when never reminded. */
    public LocalDate claimReminded(String sheetId, long claimId) {
        List<Date> d = jdbc.queryForList("SELECT reminded FROM claim WHERE id = ? AND sheet_id = ?", Date.class, claimId, sheetId);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    /** Mark the claim escalated; false when it already was (a claim is escalated at most once). */
    public boolean escalateClaim(String sheetId, long claimId) {
        return jdbc.update("UPDATE claim SET escalated = TRUE WHERE id = ? AND sheet_id = ? AND escalated = FALSE",
                claimId, sheetId) == 1;
    }

    /** The sheet's grace days, or null when off. */
    public Integer graceDays(String sheetId) {
        List<Integer> d = jdbc.queryForList("SELECT grace_days FROM sheet WHERE id = ?", Integer.class, sheetId);
        return d.isEmpty() ? null : d.get(0);
    }

    public void setGraceDays(String sheetId, Integer days) {
        jdbc.update("UPDATE sheet SET grace_days = ? WHERE id = ?", days, sheetId);
    }

    public void setPolicyDate(String sheetId, LocalDate date) {
        jdbc.update("UPDATE sheet SET policy_date = ? WHERE id = ?", date == null ? null : Date.valueOf(date), sheetId);
    }

    /** How a claim's live figures round: half up when its rounding date is before the policy date (blank: the
     *  sheet's today), half to even on or after it. */
    static RoundingMode rounding(LocalDate roundingDate, LocalDate policyDate, LocalDate today) {
        return rounding(null, roundingDate, policyDate, today);
    }

    /** How a claim's live figures round: by the sheet's rounding mode in force on its rounding date when one is,
     *  else by the policy date. */
    static RoundingMode rounding(DatedSettings settings, LocalDate roundingDate, LocalDate policyDate, LocalDate today) {
        RoundingMode set = settings == null ? null : settings.rounding(roundingDate);
        if (set != null) {
            return set;
        }
        LocalDate policy = policyDate == null ? today : policyDate;
        return roundingDate.isBefore(policy) ? RoundingMode.HALF_UP : RoundingMode.HALF_EVEN;
    }

    /** The claim dates of the sheet by claim number: a correction rounds by the date of the claim it corrects. */
    private Map<String, LocalDate> datesByNumber(String sheetId) {
        Map<String, LocalDate> dates = new java.util.HashMap<>();
        jdbc.query("SELECT number, claim_date FROM claim WHERE sheet_id = ? AND number IS NOT NULL",
                rs -> {
                    dates.put(rs.getString("number"), rs.getDate("claim_date").toLocalDate());
                }, sheetId);
        return dates;
    }

    /** The date a claim rounds by: the date of the claim it corrects, else its own. */
    private static LocalDate roundingDate(LocalDate date, String corrects, Map<String, LocalDate> byNumber) {
        return corrects != null && byNumber.containsKey(corrects) ? byNumber.get(corrects) : date;
    }

    /** The rounding of a claim of the sheet's live figures. */
    public RoundingMode claimRounding(String sheetId, long claimId) {
        LocalDate today = today(sheetId);
        Map<String, LocalDate> byNumber = datesByNumber(sheetId);
        List<LocalDate> d = jdbc.query("SELECT claim_date, corrects FROM claim WHERE id = ? AND sheet_id = ?",
                (rs, n) -> roundingDate(rs.getDate("claim_date").toLocalDate(), rs.getString("corrects"),
                        byNumber), claimId, sheetId);
        return d.isEmpty() || today == null ? RoundingMode.HALF_EVEN : rounding(settings(sheetId), d.get(0), policyDate(sheetId), today);
    }

    /** A plan as stored. */
    public record StoredPlan(long id, long personId, BigDecimal amount, LocalDate start, Integer every, Integer day,
            LocalDate end, String targetSheet) {
        /** The plan dates from the start up to and including {@code last}: the start then every N days, or, for a
         *  monthly plan, the day in every month from the start's month (falling on the month's last day when beyond
         *  it), those before the start left out. */
        public List<LocalDate> datesUpTo(LocalDate last) {
            List<LocalDate> out = new ArrayList<>();
            if (day != null) {
                for (java.time.YearMonth m = java.time.YearMonth.from(start); !m.atDay(1).isAfter(last); m = m.plusMonths(1)) {
                    LocalDate d = m.atDay(Math.min(day, m.lengthOfMonth()));
                    if (!d.isBefore(start) && !d.isAfter(last)) {
                        out.add(d);
                    }
                }
            } else {
                for (LocalDate d = start; !d.isAfter(last); d = d.plusDays(every)) {
                    out.add(d);
                }
            }
            return out;
        }

        /** The first {@code count} plan dates after {@code after} and on or before the end, those {@code skipped}
         *  left out. */
        public List<LocalDate> nextDates(LocalDate after, int count, java.util.function.Predicate<LocalDate> skipped) {
            List<LocalDate> out = new ArrayList<>();
            if (day != null) {
                for (java.time.YearMonth m = java.time.YearMonth.from(start); out.size() < count
                        && !m.atDay(1).isAfter(end); m = m.plusMonths(1)) {
                    LocalDate d = m.atDay(Math.min(day, m.lengthOfMonth()));
                    if (!d.isBefore(start) && d.isAfter(after) && !d.isAfter(end) && !skipped.test(d)) {
                        out.add(d);
                    }
                }
            } else {
                LocalDate d = start;
                if (after.isAfter(start)) {
                    long steps = java.time.temporal.ChronoUnit.DAYS.between(start, after) / every + 1;
                    d = start.plusDays(steps * every);
                }
                for (; out.size() < count && !d.isAfter(end); d = d.plusDays(every)) {
                    if (d.isAfter(after) && !skipped.test(d)) {
                        out.add(d);
                    }
                }
            }
            return out;
        }
    }

    /** The sheet's plans, in the order they were added. */
    public List<StoredPlan> storedPlans(String sheetId) {
        return jdbc.query("SELECT id, person_id, amount, start_date, every_days, month_day, end_date, target_sheet_id FROM plan"
                + " WHERE sheet_id = ?"
                + " ORDER BY id", (rs, n) -> new StoredPlan(rs.getLong("id"), rs.getLong("person_id"),
                        rs.getBigDecimal("amount").setScale(2), rs.getDate("start_date").toLocalDate(),
                        rs.getObject("every_days", Integer.class), rs.getObject("month_day", Integer.class),
                        rs.getDate("end_date").toLocalDate(), rs.getString("target_sheet_id")), sheetId);
    }

    /** Add a plan to a person of the sheet; {@code targetSheet} names the descendant its claims go to (null: none). */
    public void addPlan(String sheetId, long personId, BigDecimal amount, LocalDate start, Integer every, Integer day,
            LocalDate end, String targetSheet) {
        jdbc.update("INSERT INTO plan (sheet_id, person_id, amount, start_date, every_days, month_day, end_date,"
                + " target_sheet_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", sheetId, personId, amount, Date.valueOf(start),
                every, day, Date.valueOf(end), targetSheet);
    }

    /** The id of the person of the sheet with exactly this name (case-insensitive), or null when there is none. */
    public Long personIdByOwnName(String sheetId, String name) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND name_key = LOWER(?)",
                Long.class, sheetId, name);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** A plan of the sheet as stored, or null when there is none. */
    public StoredPlan storedPlan(String sheetId, long planId) {
        return storedPlans(sheetId).stream().filter(p -> p.id() == planId).findFirst().orElse(null);
    }

    /** Change a plan's amount from a day: the plan takes the new amount and the change is recorded. */
    public void changePlanAmount(String sheetId, long planId, LocalDate on, BigDecimal amount) {
        jdbc.update("UPDATE plan SET amount = ? WHERE sheet_id = ? AND id = ?", amount, sheetId, planId);
        jdbc.update("INSERT INTO plan_change (sheet_id, plan_id, changed_on, amount) VALUES (?, ?, ?, ?)", sheetId,
                planId, Date.valueOf(on), amount);
    }

    /** A plan's amount changes, oldest first, each as {@code <date> amount=<amount>}. */
    public List<String> planChanges(String sheetId, long planId) {
        return jdbc.query("SELECT changed_on, amount FROM plan_change WHERE sheet_id = ? AND plan_id = ? ORDER BY id",
                (rs, n) -> rs.getDate("changed_on").toLocalDate() + " amount="
                        + rs.getBigDecimal("amount").setScale(2).toPlainString(), sheetId, planId);
    }

    /** Whether a plan of the sheet is paused: it has a pause not yet resumed. */
    public boolean planPaused(String sheetId, long planId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM plan_pause WHERE sheet_id = ? AND plan_id = ?"
                + " AND resumed_on IS NULL", Integer.class, sheetId, planId);
        return n != null && n > 0;
    }

    /** Pause a plan of the sheet from a day. */
    public void pausePlan(String sheetId, long planId, LocalDate from) {
        jdbc.update("INSERT INTO plan_pause (sheet_id, plan_id, paused_from) VALUES (?, ?, ?)", sheetId, planId,
                Date.valueOf(from));
    }

    /** Resume a paused plan of the sheet on a day. */
    public void resumePlan(String sheetId, long planId, LocalDate on) {
        jdbc.update("UPDATE plan_pause SET resumed_on = ? WHERE sheet_id = ? AND plan_id = ? AND resumed_on IS NULL",
                Date.valueOf(on), sheetId, planId);
    }

    /** The plan dates of a plan of the sheet that its pauses skip: on or after a day it was paused and before the
     *  day it was resumed (or any day after, while still paused). */
    public java.util.function.Predicate<LocalDate> planSkipped(String sheetId, long planId) {
        List<LocalDate[]> pauses = jdbc.query("SELECT paused_from, resumed_on FROM plan_pause WHERE sheet_id = ?"
                + " AND plan_id = ?", (rs, n) -> new LocalDate[] { rs.getDate("paused_from").toLocalDate(),
                        rs.getDate("resumed_on") == null ? null : rs.getDate("resumed_on").toLocalDate() },
                sheetId, planId);
        return d -> pauses.stream().anyMatch(x -> !d.isBefore(x[0]) && (x[1] == null || d.isBefore(x[1])));
    }

    /** The plan dates a plan of the sheet has made its claim for. */
    public Set<LocalDate> planDatesMade(String sheetId, long planId) {
        return new java.util.HashSet<>(jdbc.query("SELECT plan_date FROM plan_made WHERE sheet_id = ? AND plan_id = ?",
                (rs, n) -> rs.getDate("plan_date").toLocalDate(), sheetId, planId));
    }

    /** Record that a plan of the sheet made its claim for a plan date. */
    public void planMade(String sheetId, long planId, LocalDate date, long claimId) {
        jdbc.update("INSERT INTO plan_made (sheet_id, plan_id, plan_date, claim_id) VALUES (?, ?, ?, ?)", sheetId,
                planId, Date.valueOf(date), claimId);
    }

    /** The ids of the claims a plan of the sheet made, oldest plan date first (on the plan's target sheet, if any). */
    public List<Long> planClaimIds(String sheetId, long planId) {
        return jdbc.queryForList("SELECT claim_id FROM plan_made WHERE sheet_id = ? AND plan_id = ?"
                + " AND claim_id IS NOT NULL ORDER BY plan_date, id", Long.class, sheetId, planId);
    }

    /** The sheet's plans as the screen shows them, in the order they were added. */
    public List<Plan> plans(String sheetId) {
        Map<Long, Integer> counts = new HashMap<>();
        jdbc.query("SELECT plan_id, COUNT(*) AS n FROM plan_made WHERE sheet_id = ? GROUP BY plan_id",
                rs -> { counts.put(rs.getLong("plan_id"), rs.getInt("n")); }, sheetId);
        LocalDate today = today(sheetId);
        List<Plan> out = new ArrayList<>();
        for (StoredPlan p : storedPlans(sheetId)) {
            String next = today == null ? "" : String.join(", ",
                    p.nextDates(today, 5, planSkipped(sheetId, p.id())).stream().map(LocalDate::toString).toList());
            out.add(new Plan(p.id(), p.personId(), p.amount().toPlainString(), p.start().toString(), p.every(),
                    p.day(), p.end().toString(), counts.getOrDefault(p.id(), 0), next, planPaused(sheetId, p.id()),
                    planChanges(sheetId, p.id())));
        }
        return out;
    }

    /** A period as stored. */
    public record StoredPeriod(String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal,
            boolean soft, Integer cap, BigDecimal classicTotal, boolean locked) {
        boolean contains(LocalDate date) {
            return !date.isBefore(from) && !date.isAfter(to);
        }
    }

    /** The periods of the sheet, in from-date order. */
    public List<StoredPeriod> periods(String sheetId) {
        return jdbc.query("SELECT name, from_date, to_date, closed, closed_total, soft, cap, classic_total, locked FROM period"
                + " WHERE sheet_id = ?"
                + " ORDER BY from_date",
                (rs, n) -> new StoredPeriod(rs.getString("name"), rs.getDate("from_date").toLocalDate(),
                        rs.getDate("to_date").toLocalDate(), rs.getBoolean("closed"), rs.getBigDecimal("closed_total"),
                        rs.getBoolean("soft"), rs.getObject("cap", Integer.class), rs.getBigDecimal("classic_total"),
                        rs.getBoolean("locked")),
                sheetId);
    }

    /** Close a period of the sheet, fixing its due-total and every person's figure for it as they are now. */
    public void closePeriod(String sheetId, String name, BigDecimal total, List<Person> people) {
        closePeriod(sheetId, name, total, people, false);
    }

    /** Close (soft: soft-close) a period of the sheet, fixing its due-total and every person's figure for it as they
     *  are now; a soft-closed period's claims can still be changed. */
    public void closePeriod(String sheetId, String name, BigDecimal total, List<Person> people, boolean soft) {
        // every pool member's cut is fixed for the period as it stands now
        jdbc.update("DELETE FROM period_pool_cut WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        for (Pool pool : find(sheetId).pools()) {
            for (PoolMember m : pool.members()) {
                jdbc.update("INSERT INTO period_pool_cut (sheet_id, period_name, pool_name, member_key, cut)"
                        + " VALUES (?, ?, ?, ?, ?)", sheetId, name, pool.name(), m.key(),
                        m.cut() == null ? null : new BigDecimal(m.cut()));
            }
        }
        jdbc.update("UPDATE period SET closed = TRUE, soft = ?, closed_total = ?, classic_total = ?"
                + " WHERE sheet_id = ? AND name = ?", soft, total, classicPeriodDueAtEnd(sheetId, people, name),
                sheetId, name);
        for (Person p : people) {
            PeriodDue pd = p.periodDues().stream().filter(d -> d.period().equals(name)).findFirst().orElse(null);
            String due = pd == null ? "0.00" : pd.dueTotal();
            String carried = pd == null || pd.carried() == null ? "0.00" : pd.carried();
            jdbc.update("INSERT INTO person_period_due (sheet_id, period_name, person_id, due_total, carried)"
                    + " VALUES (?, ?, ?, ?, ?)", sheetId, name, p.id(), new BigDecimal(due), new BigDecimal(carried));
        }
    }

    /** A period's classic due-total as it is now: the due shown of every claim whose due-by lies in it and that counts
     *  by its status now (OPEN, SETTLED or PENDING; deferral, holds and retirement as for the live totals), n/a skipped. */
    /** How many claims belong to the period (their due-by falls in it), VOID and DELETED ones left out. */
    static int periodClaimsCount(List<Person> people, String period) {
        int count = 0;
        for (Person p : people) {
            for (Claim c : p.claims()) {
                if (period.equals(c.period()) && !"VOID".equals(c.status()) && !"DELETED".equals(c.status())) {
                    count++;
                }
            }
        }
        return count;
    }

    /** A period's classic due-total as fixed at closing: the due shown of every claim whose due-by lies in it and
     *  whose status at the end of the period's last day (as its log records it) counts (OPEN, SETTLED or PENDING;
     *  deferral and retirement as for the live totals), n/a skipped. */
    private BigDecimal classicPeriodDueAtEnd(String sheetId, List<Person> people, String period) {
        LocalDate end = periods(sheetId).stream().filter(p -> p.name().equals(period)).map(StoredPeriod::to)
                .findFirst().orElse(null);
        if (end == null) {
            return classicPeriodDue(people, period);
        }
        Map<Long, ClaimStatus> atEnd = statusesOn(sheetId, end);
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (Person p : people) {
            for (Claim c : p.claims()) {
                ClaimStatus status = atEnd.get(c.id());
                if (status != null && status.counts() && !c.deferred() && period.equals(c.period())
                        && !NA.equals(c.due()) && (c.counting() || !ClaimStatus.valueOf(c.status()).counts())) {
                    sum = sum.add(new BigDecimal(c.due()));
                }
            }
        }
        return sum;
    }

    static BigDecimal classicPeriodDue(List<Person> people, String period) {
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (Person p : people) {
            for (Claim c : p.claims()) {
                if (c.counting() && period.equals(c.period()) && !NA.equals(c.due())) {
                    sum = sum.add(new BigDecimal(c.due()));
                }
            }
        }
        return sum;
    }

    /** The carried figures fixed for the closed periods of the sheet: period name to person id to carried (rows fixed
     *  before carried was kept are left out, so show live). */
    private Map<String, Map<Long, BigDecimal>> fixedPeriodCarried(String sheetId) {
        Map<String, Map<Long, BigDecimal>> fixed = new LinkedHashMap<>();
        jdbc.query("SELECT period_name, person_id, carried FROM person_period_due WHERE sheet_id = ?"
                + " AND carried IS NOT NULL",
                rs -> {
                    fixed.computeIfAbsent(rs.getString("period_name"), k -> new LinkedHashMap<>())
                            .put(rs.getLong("person_id"), rs.getBigDecimal("carried").setScale(2));
                }, sheetId);
        return fixed;
    }

    /** The opening balances of the sheet: period name to person id to the sum of the amounts pasted. */
    private Map<String, Map<Long, BigDecimal>> openings(String sheetId) {
        Map<String, Map<Long, BigDecimal>> openings = new LinkedHashMap<>();
        jdbc.query("SELECT period_name, person_id, amount FROM person_opening WHERE sheet_id = ?",
                rs -> {
                    openings.computeIfAbsent(rs.getString("period_name"), k -> new LinkedHashMap<>())
                            .put(rs.getLong("person_id"), rs.getBigDecimal("amount").setScale(2));
                }, sheetId);
        return openings;
    }

    /** Adds an amount to a person's opening balance for a period of the sheet. */
    public void addOpening(String sheetId, long personId, String period, BigDecimal amount) {
        int added = jdbc.update("UPDATE person_opening SET amount = amount + ? WHERE sheet_id = ? AND period_name = ?"
                + " AND person_id = ?", amount, sheetId, period, personId);
        if (added == 0) {
            jdbc.update("INSERT INTO person_opening (sheet_id, period_name, person_id, amount) VALUES (?, ?, ?, ?)",
                    sheetId, period, personId, amount);
        }
    }

    /** The figures fixed for the closed periods of the sheet: period name to person id to due-total. */
    private Map<String, Map<Long, BigDecimal>> fixedPeriodDues(String sheetId) {
        Map<String, Map<Long, BigDecimal>> fixed = new LinkedHashMap<>();
        jdbc.query("SELECT period_name, person_id, due_total FROM person_period_due WHERE sheet_id = ?",
                rs -> {
                    fixed.computeIfAbsent(rs.getString("period_name"), k -> new LinkedHashMap<>())
                            .put(rs.getLong("person_id"), rs.getBigDecimal("due_total").setScale(2));
                }, sheetId);
        return fixed;
    }

    /** Reopen a closed period of the sheet, so its due-total is live again. */
    public void reopenPeriod(String sheetId, String name) {
        jdbc.update("UPDATE period SET closed = FALSE, soft = FALSE, closed_total = NULL, classic_total = NULL"
                + " WHERE sheet_id = ? AND name = ?",
                sheetId, name);
        jdbc.update("DELETE FROM person_period_due WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM period_pool_cut WHERE sheet_id = ? AND period_name = ?", sheetId, name);
    }

    /** Lock or unlock a period of the sheet; a locked period cannot be reopened. */
    public void lockPeriod(String sheetId, String name, boolean locked) {
        jdbc.update("UPDATE period SET locked = ? WHERE sheet_id = ? AND name = ?", locked, sheetId, name);
    }

    /** Whether the date lies inside a soft-closed period of the sheet. */
    public boolean inSoftClosedPeriod(String sheetId, LocalDate date) {
        return !jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND closed AND soft"
                + " AND from_date <= ? AND to_date >= ?", String.class, sheetId, Date.valueOf(date), Date.valueOf(date))
                .isEmpty();
    }

    /** Refuse when the date lies inside a closed (not soft-closed) period of the sheet. */
    public void checkOpenPeriod(String sheetId, LocalDate date) throws ClosedPeriodException {
        List<String> names = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND closed AND NOT soft"
                + " AND from_date <= ? AND to_date >= ?", String.class, sheetId, Date.valueOf(date), Date.valueOf(date));
        if (!names.isEmpty()) {
            throw new ClosedPeriodException(names.get(0));
        }
    }

    /** Whether a claim of the sheet is a late entry. */
    public boolean lateEntry(String sheetId, long claimId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT late_entry FROM claim WHERE id = ? AND sheet_id = ?",
                Boolean.class, claimId, sheetId));
    }

    /** Lock the sheet's row until the transaction ends. */
    public void lockSheet(String id) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, id);
    }

    /** Whether a period of the sheet already has this name, ignoring case. */
    public boolean periodNameInUse(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name_key = LOWER(?)",
                Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** The name of a period of the sheet sharing a date with from..to (inclusive), or null when none does. */
    public String overlappingPeriod(String sheetId, LocalDate from, LocalDate to) {
        List<String> names = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND from_date <= ?"
                + " AND to_date >= ? ORDER BY from_date", String.class, sheetId, Date.valueOf(to), Date.valueOf(from));
        return names.isEmpty() ? null : names.get(0);
    }

    public void addPeriod(String sheetId, String name, LocalDate from, LocalDate to, Integer cap) {
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, cap) VALUES (?, ?, ?, ?, ?)",
                sheetId, name, Date.valueOf(from), Date.valueOf(to), cap);
    }

    /** How many OPEN or PENDING claims the claim's person has whose due-by lies from..to (inclusive). */
    public int liveClaimsInRange(String sheetId, long claimId, LocalDate from, LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim c WHERE c.sheet_id = ? AND c.person_id ="
                + " (SELECT o.person_id FROM claim o WHERE o.id = ? AND o.sheet_id = ?)"
                + " AND c.status IN ('OPEN', 'PENDING') AND c.due_by >= ? AND c.due_by <= ?",
                Integer.class, sheetId, claimId, sheetId, Date.valueOf(from), Date.valueOf(to));
        return n == null ? 0 : n;
    }

    /** The holidays of the sheet, in date order. */
    public List<LocalDate> holidays(String sheetId) {
        return jdbc.query("SELECT holiday_date FROM holiday WHERE sheet_id = ? ORDER BY holiday_date",
                (rs, n) -> rs.getDate("holiday_date").toLocalDate(), sheetId);
    }

    public void addHoliday(String sheetId, LocalDate date) {
        jdbc.update("INSERT INTO holiday (sheet_id, holiday_date) VALUES (?, ?)", sheetId, Date.valueOf(date));
    }

    /** The claim templates of the sheet, by name. */
    public List<ClaimTemplate> templates(String sheetId) {
        return jdbc.query("SELECT name, amount, note FROM claim_template WHERE sheet_id = ? ORDER BY name",
                (rs, n) -> new ClaimTemplate(rs.getString("name"), rs.getBigDecimal("amount").setScale(2).toPlainString(),
                        rs.getString("note")), sheetId);
    }

    /** The sheet's claim template of that name as it is now, or null when there is none. */
    public ClaimTemplate template(String sheetId, String name) {
        return templates(sheetId).stream().filter(t -> t.name().equals(name)).findFirst().orElse(null);
    }

    /** Saves a claim template, replacing the sheet's template of the same name. */
    public void saveTemplate(String sheetId, String name, BigDecimal amount, String note) {
        if (jdbc.update("UPDATE claim_template SET amount = ?, note = ? WHERE sheet_id = ? AND name = ?", amount, note,
                sheetId, name) == 0) {
            jdbc.update("INSERT INTO claim_template (sheet_id, name, amount, note) VALUES (?, ?, ?, ?)", sheetId, name,
                    amount, note);
        }
    }

    /** The sheet's pools in the order they were added, each with its members (in the order added) and total share: a
     *  retired member's share counts as given toward the total (it is spread over the others in the cuts), and a member whose
     *  membership dates do not include the sheet's today is left out entirely (no share in the total, no cut). A pool that is a member of
     *  none has the sheet's pot; a pool that is a member of another has its cut in that pool as its pot (none when
     *  the pool above is unbalanced or has no pot). */
    private List<Pool> pools(String sheetId, List<Person> people, BigDecimal pot, LocalDate today, boolean asOf) {
        // asOf: as the pools stood at the end of the day today, leaving out what was added after it, and counting a
        // person retired only when the retirement had been made by then
        java.util.Set<Long> retiredThen = asOf ? retiredOn(sheetId, today) : null;
        String addedPool = asOf ? " AND (added_on IS NULL OR added_on <= ?)" : "";
        String addedMember = asOf ? " AND (m.added_on IS NULL OR m.added_on <= ?)" : "";
        Object[] args = asOf ? new Object[] { sheetId, Date.valueOf(today) } : new Object[] { sheetId };
        Map<Long, Person> byId = new java.util.HashMap<>();
        java.util.Set<Long> onHold = new java.util.HashSet<>();
        for (Person p : people) {
            byId.put(p.id(), p);
            if (p.holds() != null && p.holds().stream().anyMatch(h -> h.covers(today))) {
                onHold.add(p.id());
            }
        }
        Map<Long, String> names = new java.util.LinkedHashMap<>();
        jdbc.query("SELECT id, name FROM pool WHERE sheet_id = ?" + addedPool + " ORDER BY id",
                rs -> { names.put(rs.getLong("id"), rs.getString("name")); }, args);
        Map<Long, List<PoolMember>> members = new java.util.HashMap<>();
        Map<Long, Long> parentOf = new java.util.HashMap<>();
        jdbc.query("SELECT m.pool_id, m.person_id, m.member_pool_id, m.share, m.from_date, m.to_date, p.name,"
                + " p.retired_from FROM pool_member m"
                + " LEFT JOIN person p ON p.id = m.person_id WHERE m.sheet_id = ?" + addedMember + " ORDER BY m.id", rs -> {
                    long poolId = rs.getLong("pool_id");
                    if (!names.containsKey(poolId)) {
                        return;
                    }
                    String share = rs.getBigDecimal("share").setScale(2).toPlainString();
                    java.sql.Date fromDate = rs.getDate("from_date");
                    java.sql.Date toDate = rs.getDate("to_date");
                    boolean dated = (fromDate == null || !today.isBefore(fromDate.toLocalDate()))
                            && (toDate == null || !today.isAfter(toDate.toLocalDate()));
                    long inner = rs.getLong("member_pool_id");
                    if (!rs.wasNull()) {
                        if (!names.containsKey(inner)) {
                            return;
                        }
                        parentOf.put(inner, poolId);
                        String innerName = names.get(inner);
                        members.computeIfAbsent(poolId, k -> new ArrayList<>())
                                .add(new PoolMember(null, innerName, innerName, share, false, dated));
                        return;
                    }
                    long pid = rs.getLong("person_id");
                    Person person = byId.get(pid);
                    boolean retired = retiredThen != null ? retiredThen.contains(pid)
                            : person != null ? person.retiredFrom() != null : rs.getDate("retired_from") != null;
                    members.computeIfAbsent(poolId, k -> new ArrayList<>()).add(new PoolMember(pid, null,
                            rs.getString("name"), share, retired, dated));
                }, args);
        Map<String, Long> idOf = new java.util.HashMap<>();
        names.forEach((poolId, name) -> idOf.put(name, poolId));
        BigDecimal hundred = new BigDecimal("100.00");
        Map<Long, Pool> built = new java.util.HashMap<>();
        // pools that are members of none first, then each pool's members below it, so a pool's pot is known in time
        java.util.Deque<Long> queue = new java.util.ArrayDeque<>();
        Map<Long, BigDecimal> potOf = new java.util.HashMap<>();
        for (Long poolId : names.keySet()) {
            if (!parentOf.containsKey(poolId)) {
                queue.add(poolId);
                potOf.put(poolId, pot);
            }
        }
        while (!queue.isEmpty()) {
            long poolId = queue.poll();
            List<PoolMember> list = members.getOrDefault(poolId, List.of());
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            for (PoolMember m : list) {
                if (m.active()) {
                    total = total.add(new BigDecimal(m.share()));
                }
            }
            boolean balanced = total.compareTo(hundred) == 0;
            BigDecimal own = potOf.get(poolId);
            List<PoolMember> shown = balanced && own != null ? withCuts(list, own, onHold) : list;
            built.put(poolId, new Pool(names.get(poolId), shown, total.toPlainString(), balanced));
            for (PoolMember m : shown) {
                if (m.pool() != null) {
                    Long inner = idOf.get(m.pool());
                    if (inner != null && !built.containsKey(inner) && !potOf.containsKey(inner)) {
                        potOf.put(inner, m.cut() == null ? null : new BigDecimal(m.cut()));
                        queue.add(inner);
                    }
                }
            }
        }
        List<Pool> pools = new ArrayList<>();
        for (Long poolId : names.keySet()) {
            Pool p = built.get(poolId);
            if (p == null) { // only on a cycle, which adding a member refuses
                List<PoolMember> list = members.getOrDefault(poolId, List.of());
                p = new Pool(names.get(poolId), list, "0.00", false);
            }
            pools.add(p);
        }
        pools.addAll(crewPools(sheetId, byId, pot, onHold, asOf ? today : null, retiredThen));
        return pools;
    }

    /** The ids of the sheet's people retired at the end of the day: a retirement made (retired_on) by then, either
     *  still on the person or a past one not yet undone by then. */
    private java.util.Set<Long> retiredOn(String sheetId, LocalDate day) {
        java.util.Set<Long> ids = new java.util.HashSet<>();
        Date d = Date.valueOf(day);
        ids.addAll(jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND retired_from IS NOT NULL"
                + " AND (retired_on IS NULL OR retired_on <= ?)", Long.class, sheetId, d));
        ids.addAll(jdbc.queryForList("SELECT person_id FROM person_retirement WHERE sheet_id = ?"
                + " AND (retired_on IS NULL OR retired_on <= ?) AND to_date > ?", Long.class, sheetId, d, d));
        return ids;
    }

    /** The pools with each member's cut at the end of each period whose to-date is on or before today: the pools,
     *  their members, the pot and the holds as they stood then, with that day as the sheet's today. A closed or
     *  soft-closed period instead shows the cuts fixed when it was closed (whatever its to-date), until reopened. */
    private List<Pool> withPeriodCuts(String sheetId, List<Pool> pools, List<Person> people,
            List<StoredPeriod> stored, LocalDate today) {
        Map<String, Map<String, Map<String, String>>> cuts = new HashMap<>(); // pool -> member key -> period -> cut
        // the cuts fixed when a period was closed or soft-closed: period -> pool -> member key -> cut
        Map<String, Map<String, Map<String, String>>> fixed = new HashMap<>();
        jdbc.query("SELECT period_name, pool_name, member_key, cut FROM period_pool_cut WHERE sheet_id = ?", rs -> {
            BigDecimal cut = rs.getBigDecimal("cut");
            fixed.computeIfAbsent(rs.getString("period_name"), k -> new HashMap<>())
                    .computeIfAbsent(rs.getString("pool_name"), k -> new HashMap<>())
                    .put(rs.getString("member_key"), cut == null ? null : cut.setScale(2).toPlainString());
        }, sheetId);
        java.util.function.Predicate<StoredPeriod> shownPeriod = sp -> !sp.to().isAfter(today)
                || (sp.closed() && fixed.containsKey(sp.name()));
        for (StoredPeriod sp : stored) {
            LocalDate end = sp.to();
            if (sp.closed() && fixed.containsKey(sp.name())) {
                fixed.get(sp.name()).forEach((pool, byKey) -> byKey.forEach((key, cut) -> {
                    if (cut != null) {
                        cuts.computeIfAbsent(pool, k -> new HashMap<>())
                                .computeIfAbsent(key, k -> new LinkedHashMap<>()).put(sp.name(), cut);
                    }
                }));
                continue;
            }
            if (end.isAfter(today)) {
                continue;
            }
            for (Pool then : pools(sheetId, people, potOn(sheetId, end), end, true)) {
                for (PoolMember m : then.members()) {
                    if (m.cut() != null) {
                        cuts.computeIfAbsent(then.name(), k -> new HashMap<>())
                                .computeIfAbsent(m.key(), k -> new LinkedHashMap<>()).put(sp.name(), m.cut());
                    }
                }
            }
        }
        List<Pool> out = new ArrayList<>();
        for (Pool p : pools) {
            Map<String, Map<String, String>> byMember = cuts.getOrDefault(p.name(), Map.of());
            List<PoolMember> members = new ArrayList<>();
            for (PoolMember m : p.members()) {
                Map<String, String> periodCuts = new LinkedHashMap<>();
                Map<String, String> found = byMember.getOrDefault(m.key(), Map.of());
                for (StoredPeriod sp : stored) {
                    if (shownPeriod.test(sp)) {
                        periodCuts.put(sp.name(), found.get(sp.name()));
                    }
                }
                members.add(m.withPeriodCuts(periodCuts));
            }
            out.add(new Pool(p.name(), members, p.totalShare(), p.balanced(), p.crew()));
        }
        return out;
    }

    /** The pot as it stood at the end of the day: the one set on the latest day on or before it, null when none. */
    private BigDecimal potOn(String sheetId, LocalDate day) {
        List<BigDecimal> p = jdbc.queryForList("SELECT pot FROM pot_history WHERE sheet_id = ? AND set_on <= ?"
                + " ORDER BY set_on DESC LIMIT 1", BigDecimal.class, sheetId, Date.valueOf(day));
        return p.isEmpty() || p.get(0) == null ? null : p.get(0).setScale(2);
    }

    /** Each crew of the sheet as a pool of the same name, after the sheet's own pools, in the order the crews were
     *  added: its lead and then its members (in the order added) at equal shares of 100.00, split as patrons' shares
     *  are (the remainder on the lead), with the sheet's pot cut as any pool's is. */
    private List<Pool> crewPools(String sheetId, Map<Long, Person> byId, BigDecimal pot, java.util.Set<Long> onHold,
            LocalDate asOf, java.util.Set<Long> retiredThen) {
        String addedCrew = asOf != null ? " AND (c.added_on IS NULL OR c.added_on <= ?)" : "";
        String addedMember = asOf != null ? " AND (m.added_on IS NULL OR m.added_on <= ?)" : "";
        Object[] args = asOf != null ? new Object[] { sheetId, Date.valueOf(asOf) } : new Object[] { sheetId };
        Map<Long, String> names = new java.util.LinkedHashMap<>();
        Map<Long, List<Long>> ids = new HashMap<>();
        Map<Long, String> personNames = new HashMap<>();
        java.util.Set<Long> retiredIds = new java.util.HashSet<>();
        jdbc.query("SELECT c.id, c.name, c.lead_id, p.name AS lead_name, p.retired_from FROM crew c LEFT JOIN person p"
                + " ON p.id = c.lead_id AND p.sheet_id = c.sheet_id WHERE c.sheet_id = ?" + addedCrew + " ORDER BY c.id", rs -> {
                    long crewId = rs.getLong("id");
                    names.put(crewId, rs.getString("name"));
                    List<Long> list = ids.computeIfAbsent(crewId, k -> new ArrayList<>());
                    if (rs.getObject("lead_id") != null && rs.getString("lead_name") != null) {
                        list.add(rs.getLong("lead_id"));
                        personNames.put(rs.getLong("lead_id"), rs.getString("lead_name"));
                        if (rs.getDate("retired_from") != null) {
                            retiredIds.add(rs.getLong("lead_id"));
                        }
                    }
                }, args);
        jdbc.query("SELECT m.crew_id, m.person_id, p.name, p.retired_from FROM crew_member m JOIN person p"
                + " ON p.id = m.person_id AND p.sheet_id = m.sheet_id WHERE m.sheet_id = ?" + addedMember + " ORDER BY m.id", rs -> {
                    if (rs.getDate("retired_from") != null) {
                        retiredIds.add(rs.getLong("person_id"));
                    }
                    List<Long> list = ids.get(rs.getLong("crew_id"));
                    long pid = rs.getLong("person_id");
                    if (list != null && !list.contains(pid)) {
                        list.add(pid);
                        personNames.put(pid, rs.getString("name"));
                    }
                }, args);
        List<Pool> out = new ArrayList<>();
        for (Map.Entry<Long, String> crew : names.entrySet()) {
            List<Long> list = ids.get(crew.getKey());
            List<BigDecimal> shares = patronShares(list.size());
            List<PoolMember> members = new ArrayList<>();
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            for (int i = 0; i < list.size(); i++) {
                long pid = list.get(i);
                Person person = byId.get(pid);
                boolean retired = retiredThen != null ? retiredThen.contains(pid)
                        : person != null ? person.retiredFrom() != null : retiredIds.contains(pid);
                members.add(new PoolMember(pid, null, personNames.get(pid), shares.get(i).toPlainString(), retired,
                        true));
                total = total.add(shares.get(i));
            }
            boolean balanced = total.compareTo(HUNDRED) == 0;
            List<PoolMember> shown = balanced && pot != null ? withCuts(members, pot, onHold) : members;
            out.add(new Pool(crew.getValue(), shown, total.toPlainString(), balanced, true));
        }
        return out;
    }

    /** The members with their cuts of the pot. A retired member, or a person with a hold in force on the sheet's
     *  today, is left out of the cuts (0.00) and their share is spread over the others: each other member's cut is
     *  the pot times their share over the shares of the members with a cut, half-even to two decimals; the remainder
     *  goes to the smallest non-zero cut among them, the latest added on a tie (a member with no cut gets none;
     *  when none has a non-zero cut, it goes to the last member with a share). When every member is retired, the pool
     *  shows no cuts (null for each); when no member is left with a cut otherwise (all held, or held and retired),
     *  each cuts 0.00. A member whose dates do not include the sheet's today is left out: no cut at all (null). */
    private static List<PoolMember> withCuts(List<PoolMember> members, BigDecimal pot, java.util.Set<Long> onHold) {
        if (members.stream().filter(PoolMember::active).count() > 0
                && members.stream().filter(PoolMember::active).allMatch(PoolMember::retired)) {
            return members;
        }
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        boolean[] cutting = new boolean[members.size()];
        BigDecimal shares = zero;
        for (int i = 0; i < members.size(); i++) {
            PoolMember m = members.get(i);
            cutting[i] = m.active() && !m.retired() && (m.personId() == null || !onHold.contains(m.personId()));
            if (cutting[i]) {
                shares = shares.add(new BigDecimal(m.share()));
            }
        }
        List<BigDecimal> cuts = new ArrayList<>();
        BigDecimal sum = zero;
        int smallest = -1;
        int lastWithShare = -1;
        for (int i = 0; i < members.size(); i++) {
            BigDecimal cut = zero;
            if (cutting[i] && shares.signum() > 0) {
                BigDecimal share = new BigDecimal(members.get(i).share());
                cut = pot.multiply(share).divide(shares, 2, java.math.RoundingMode.HALF_EVEN);
                lastWithShare = i;
                if (cut.signum() != 0 && (smallest < 0 || cut.compareTo(cuts.get(smallest)) <= 0)) {
                    smallest = i;
                }
            }
            cuts.add(cut);
            sum = sum.add(cut);
        }
        int to = smallest >= 0 ? smallest : lastWithShare;
        if (to >= 0) {
            cuts.set(to, cuts.get(to).add(pot.subtract(sum)));
        }
        List<PoolMember> out = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            out.add(members.get(i).active() ? members.get(i).withCut(cuts.get(i).toPlainString()) : members.get(i));
        }
        return out;
    }

    /** The sheet's pot, or null when none. */
    public BigDecimal pot(String sheetId) {
        List<BigDecimal> p = jdbc.queryForList("SELECT pot FROM sheet WHERE id = ?", BigDecimal.class, sheetId);
        return p.isEmpty() || p.get(0) == null ? null : p.get(0).setScale(2);
    }

    /** The sheet's default grade (not dated): the grade a quick-added person, or an import line with a blank grade,
     *  gets; null when unset (A applies). */
    public String defaultGradeSetting(String sheetId) {
        List<String> g = jdbc.queryForList("SELECT default_grade FROM sheet WHERE id = ?", String.class, sheetId);
        return g.isEmpty() || g.get(0) == null || g.get(0).isEmpty() ? null : g.get(0);
    }

    /** The grade a new person gets when none is given: the default grade, else A. */
    public String defaultGrade(String sheetId) {
        String g = defaultGradeSetting(sheetId);
        return g == null ? "A" : g;
    }

    /** The grade a new person gets when none is given: the default grade, else A; A too when the default grade is retired. */
    public String defaultGradeForNew(String sheetId) {
        String g = defaultGrade(sheetId);
        return isGradeRetired(sheetId, g) ? "A" : g;
    }

    /** The sheet's grades: A, B and C, then those added to it in the order they were added. */
    public List<String> sheetGrades(String sheetId) {
        List<String> grades = new ArrayList<>(List.of("A", "B", "C"));
        grades.addAll(jdbc.queryForList("SELECT grade FROM grade_added WHERE owner_sheet = ? ORDER BY id", String.class,
                sheetId));
        return grades;
    }

    /** Whether the grade is one of the sheet's grades. */
    public boolean isGrade(String sheetId, String grade) {
        return sheetGrades(sheetId).contains(grade);
    }

    /** Adds the grade to the sheet's grades. */
    public void addGrade(String sheetId, String grade) {
        jdbc.update("INSERT INTO grade_added (owner_sheet, grade) VALUES (?, ?)", sheetId, grade);
    }

    /** The grades retired on the sheet, in grade order. */
    public List<String> retiredGrades(String sheetId) {
        return jdbc.queryForList("SELECT grade FROM grade_retired WHERE sheet_id = ? ORDER BY grade", String.class, sheetId);
    }

    /** Whether the grade is retired on the sheet. */
    public boolean isGradeRetired(String sheetId, String grade) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM grade_retired WHERE sheet_id = ? AND grade = ?",
                Integer.class, sheetId, grade);
        return n != null && n > 0;
    }

    /** Retires the grade on the sheet. */
    public void retireGrade(String sheetId, String grade) {
        jdbc.update("INSERT INTO grade_retired (sheet_id, grade) VALUES (?, ?)", sheetId, grade);
    }

    /** Refuses a retired grade chosen for a person. */
    public void checkGradeNotRetired(String sheetId, String grade, String where) throws InvalidPersonException {
        if (isGradeRetired(sheetId, grade)) {
            throw new InvalidPersonException(where + "Grade " + grade + " is retired");
        }
    }

    public void setDefaultGrade(String sheetId, String grade) {
        jdbc.update("UPDATE sheet SET default_grade = ? WHERE id = ?", grade, sheetId);
    }

    /** The sheet's proof kinds (not dated): comma separated, null when none. */
    public String proofKinds(String sheetId) {
        List<String> k = jdbc.queryForList("SELECT proof_kinds FROM sheet WHERE id = ?", String.class, sheetId);
        return k.isEmpty() || k.get(0) == null || k.get(0).isEmpty() ? null : k.get(0);
    }

    public void setProofKinds(String sheetId, String kinds) {
        jdbc.update("UPDATE sheet SET proof_kinds = ? WHERE id = ?", kinds, sheetId);
    }

    public void setPot(String sheetId, BigDecimal pot) {
        jdbc.update("UPDATE sheet SET pot = ? WHERE id = ?", pot, sheetId);
        Date on = Date.valueOf(today(sheetId));
        if (jdbc.update("UPDATE pot_history SET pot = ? WHERE sheet_id = ? AND set_on = ?", pot, sheetId, on) == 0) {
            jdbc.update("INSERT INTO pot_history (sheet_id, set_on, pot) VALUES (?, ?, ?)", sheetId, on, pot);
        }
    }

    /** The sheet's alert threshold, or null when off. */
    public BigDecimal alertThreshold(String sheetId) {
        List<BigDecimal> t = jdbc.queryForList("SELECT alert_threshold FROM sheet WHERE id = ?", BigDecimal.class,
                sheetId);
        return t.isEmpty() || t.get(0) == null ? null : t.get(0).setScale(2);
    }

    public void setAlertThreshold(String sheetId, BigDecimal threshold) {
        jdbc.update("UPDATE sheet SET alert_threshold = ? WHERE id = ?", threshold, sheetId);
    }

    /** The sheet's crews in the order they were added, each with its lead, its members (in the order added) and its
     *  due-total: the lead's and the members' due-totals as shown added up, n/a skipped, two decimals. */
    private List<Crew> crews(String sheetId, List<Person> people) {
        Map<Long, Person> byId = new HashMap<>();
        for (Person p : people) {
            byId.put(p.id(), p);
        }
        Map<Long, List<CrewMember>> members = new HashMap<>();
        jdbc.query("SELECT m.crew_id, m.person_id, p.name FROM crew_member m JOIN person p ON p.id = m.person_id"
                + " AND p.sheet_id = m.sheet_id WHERE m.sheet_id = ? ORDER BY m.id", rs -> {
                    members.computeIfAbsent(rs.getLong("crew_id"), k -> new ArrayList<>())
                            .add(new CrewMember(rs.getLong("person_id"), rs.getString("name")));
                }, sheetId);
        return jdbc.query("SELECT c.id, c.name, c.lead_id, p.name AS lead_name FROM crew c LEFT JOIN person p"
                + " ON p.id = c.lead_id AND p.sheet_id = c.sheet_id WHERE c.sheet_id = ? ORDER BY c.id", (rs, n) -> {
                    long crewId = rs.getLong("id");
                    Long leadId = rs.getObject("lead_id") == null ? null : rs.getLong("lead_id");
                    String leadName = leadId == null ? null : rs.getString("lead_name");
                    if (leadName != null && byId.get(leadId) != null) {
                        leadName = leadName + " (" + byId.get(leadId).grade() + ")";
                    }
                    List<CrewMember> list = members.getOrDefault(crewId, List.of());
                    List<Long> ids = new ArrayList<>();
                    if (leadId != null) {
                        ids.add(leadId);
                    }
                    list.forEach(m -> ids.add(m.personId()));
                    BigDecimal due = BigDecimal.ZERO.setScale(2);
                    for (Long pid : ids) {
                        Person p = byId.get(pid);
                        if (p != null && !NA.equals(p.dueTotal())) {
                            due = due.add(new BigDecimal(p.dueTotal()));
                        }
                    }
                    return new Crew(rs.getString("name"), leadId, leadName, List.copyOf(list), due.toPlainString());
                }, sheetId);
    }

    /** The id of the sheet's crew of that name, or null when it has none. */
    public Long crewId(String sheetId, String name) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM crew WHERE sheet_id = ? AND name = ?", Long.class, sheetId,
                name);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public void addCrew(String sheetId, String name, long leadId) {
        jdbc.update("INSERT INTO crew (sheet_id, name, lead_id, added_on) VALUES (?, ?, ?, ?)", sheetId, name, leadId,
                Date.valueOf(today(sheetId)));
    }

    /** The person id of the crew's lead, or null when it has none. */
    public Long crewLead(long crewId) {
        List<Long> ids = jdbc.queryForList("SELECT lead_id FROM crew WHERE id = ?", Long.class, crewId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public boolean isCrewMember(long crewId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew_member WHERE crew_id = ? AND person_id = ?",
                Integer.class, crewId, personId);
        return n != null && n > 0;
    }

    public void addCrewMember(String sheetId, long crewId, long personId) {
        jdbc.update("INSERT INTO crew_member (sheet_id, crew_id, person_id, added_on) VALUES (?, ?, ?, ?)", sheetId,
                crewId, personId, Date.valueOf(today(sheetId)));
    }

    /** The id of the sheet's pool of that name, or null when it has none. */
    public Long poolId(String sheetId, String name) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? AND name = ?", Long.class, sheetId,
                name);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public void addPool(String sheetId, String name) {
        jdbc.update("INSERT INTO pool (sheet_id, name, added_on) VALUES (?, ?, ?)", sheetId, name,
                Date.valueOf(today(sheetId)));
    }

    public boolean isPoolMember(long poolId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE pool_id = ? AND person_id = ?",
                Integer.class, poolId, personId);
        return n != null && n > 0;
    }

    /** The id of the pool that the pool is a member of, or null when it is a member of none. */
    public Long parentPool(long poolId) {
        List<Long> ids = jdbc.queryForList("SELECT pool_id FROM pool_member WHERE member_pool_id = ?", Long.class,
                poolId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** How many pools deep the chain below the pool goes, the pool itself counted: 1 when no member is a pool. */
    public int poolDepth(long poolId) {
        int deepest = 0;
        for (Long inner : jdbc.queryForList("SELECT member_pool_id FROM pool_member WHERE pool_id = ?"
                + " AND member_pool_id IS NOT NULL", Long.class, poolId)) {
            deepest = Math.max(deepest, poolDepth(inner));
        }
        return deepest + 1;
    }

    public void addPoolPoolMember(String sheetId, long poolId, long memberPoolId, BigDecimal share, LocalDate from,
            LocalDate to) {
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_id, member_pool_id, share, from_date, to_date, added_on)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", sheetId, poolId, memberPoolId, share, from, to,
                Date.valueOf(today(sheetId)));
    }

    public void addPoolMember(String sheetId, long poolId, long personId, BigDecimal share, LocalDate from,
            LocalDate to) {
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_id, person_id, share, from_date, to_date, added_on)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", sheetId, poolId, personId, share, from, to,
                Date.valueOf(today(sheetId)));
    }

    /** The void reasons of the sheet, in the order they were added. */
    /** The sheet's notes, newest first. */
    public List<SheetNote> notes(String sheetId) {
        return jdbc.query("SELECT added_on, added_by, note_text FROM sheet_note WHERE sheet_id = ? ORDER BY id DESC",
                (rs, n) -> new SheetNote(rs.getDate("added_on").toLocalDate().toString(), rs.getString("added_by"),
                        rs.getString("note_text")), sheetId);
    }

    /** Adds a note by the user, stamped with the sheet's today. */
    public void addNote(String sheetId, String user, String text) {
        jdbc.update("INSERT INTO sheet_note (sheet_id, added_on, added_by, note_text) VALUES (?, ?, ?, ?)", sheetId,
                Date.valueOf(today(sheetId)), user, text);
    }

    public List<String> voidReasons(String sheetId) {
        return jdbc.queryForList("SELECT reason FROM void_reason WHERE sheet_id = ? ORDER BY id", String.class,
                sheetId);
    }

    public void addVoidReason(String sheetId, String reason) {
        jdbc.update("INSERT INTO void_reason (sheet_id, reason) VALUES (?, ?)", sheetId, reason);
    }

    public void setVoidReason(String sheetId, long claimId, String reason) {
        jdbc.update("UPDATE claim SET void_reason = ? WHERE id = ? AND sheet_id = ?", reason, claimId, sheetId);
    }

    /** Per void reason on the sheet's list (list order), the count of its VOID claims voided with it. */
    private Map<String, Integer> voidReasonCounts(String sheetId) {
        Map<String, Integer> counts = new java.util.LinkedHashMap<>();
        for (String r : voidReasons(sheetId)) {
            counts.put(r, 0);
        }
        jdbc.query("SELECT void_reason, COUNT(*) AS n FROM claim WHERE sheet_id = ? AND status = 'VOID'"
                + " AND void_reason IS NOT NULL GROUP BY void_reason", rs -> {
                    String r = rs.getString("void_reason");
                    if (counts.containsKey(r)) {
                        counts.put(r, rs.getInt("n"));
                    }
                }, sheetId);
        return counts;
    }

    public void setToday(String id, LocalDate today) {
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id);
    }

    /** Shown for a due when the grade has no rate. */
    public static final String NA = "n/a";

    /** The rates set on the sheet, each a percent with two decimals, by grade and from-date. */
    public Rates rates(String sheetId) {
        return withParents(sheetId, ownRates(sheetId),
                parent -> asOf == null ? ownRates(parent) : ownRatesAsOf(parent, asOf));
    }

    /** The rates set on the sheet itself (none inherited). */
    private Rates ownRates(String sheetId) {
        Rates rates = new Rates();
        jdbc.query("SELECT grade, rate, from_date, to_date, version FROM rate WHERE sheet_id = ?",
                rs -> {
                    Date from = rs.getDate("from_date");
                    Date to = rs.getDate("to_date");
                    rates.put(rs.getString("grade"), from == null ? null : from.toLocalDate(),
                            rs.getBigDecimal("rate").setScale(2), to == null ? null : to.toLocalDate(),
                            rs.getInt("version"));
                }, sheetId);
        logRates(sheetId, rates, null);
        return rates;
    }

    /** Record on the rates every rate set on the sheet, in the order set (those made by the end of {@code asOf} when
     *  given), so a claim keeps the rates that applied to it when a forward-only rate came after it. */
    private void logRates(String sheetId, Rates rates, LocalDate asOf) {
        jdbc.query("SELECT grade, rate, from_date, to_date, made_on, seq, forward_only FROM rate_log WHERE sheet_id = ?"
                + " ORDER BY id", rs -> {
                    if (asOf == null || madeBy(rs.getDate("made_on"), asOf)) {
                        Date from = rs.getDate("from_date");
                        Date to = rs.getDate("to_date");
                        rates.logged(rs.getLong("seq"), rs.getString("grade"), from == null ? null : from.toLocalDate(),
                                rs.getBigDecimal("rate").setScale(2), to == null ? null : to.toLocalDate(),
                                rs.getBoolean("forward_only"));
                    }
                }, sheetId);
    }

    /** Set the rate of a grade from a date (null: from the beginning) through a date (null: no end). When the grade
     *  and from-date already have a rate, the value it replaces is kept as an older version and the new one becomes
     *  the newest version (the one in force). */
    public void setRate(String sheetId, String grade, BigDecimal rate, LocalDate from, LocalDate to) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        Date toDate = to == null ? null : Date.valueOf(to);
        jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, rate, to_date)"
                + " SELECT sheet_id, grade, from_date, version, rate, to_date FROM rate WHERE sheet_id = ? AND grade = ?"
                + " AND from_date IS NOT DISTINCT FROM ?", sheetId, grade, fromDate);
        int updated = jdbc.update("UPDATE rate SET rate = ?, to_date = ?, version = version + 1 WHERE sheet_id = ?"
                + " AND grade = ? AND from_date IS NOT DISTINCT FROM ?", rate, toDate, sheetId, grade, fromDate);
        if (updated == 0) {
            jdbc.update("INSERT INTO rate (sheet_id, grade, rate, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                    sheetId, grade, rate, fromDate, toDate);
        }
        // a rate from the sheet's today or later is forward-only: it applies only to claims added after it
        jdbc.update("INSERT INTO rate_log (sheet_id, grade, rate, from_date, to_date, made_on, forward_only) VALUES"
                + " (?, ?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?),"
                + " COALESCE(CAST(? AS DATE) >= (SELECT today FROM sheet WHERE id = ?), FALSE))",
                sheetId, grade, rate, fromDate, toDate, sheetId, fromDate, sheetId);
    }

    /** Withdraw the newest version of the grade's rate from the date (null: from the beginning): the version before
     *  it, when there is one, becomes the newest again; with none the rate is removed. The newest log entry of that
     *  rate goes too, so replaying the log gives the same rates. False (nothing changed) when there is no such rate. */
    public boolean withdrawRate(String sheetId, String grade, LocalDate from) {
        Date fromDate = from == null ? null : Date.valueOf(from);
        List<Integer> current = jdbc.queryForList("SELECT version FROM rate WHERE sheet_id = ? AND grade = ?"
                + " AND from_date IS NOT DISTINCT FROM ?", Integer.class, sheetId, grade, fromDate);
        if (current.isEmpty()) {
            return false;
        }
        List<Long> older = jdbc.queryForList("SELECT id FROM rate_version WHERE sheet_id = ? AND grade = ?"
                + " AND from_date IS NOT DISTINCT FROM ? ORDER BY version DESC, id DESC LIMIT 1", Long.class,
                sheetId, grade, fromDate);
        if (older.isEmpty()) {
            jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ? AND from_date IS NOT DISTINCT FROM ?",
                    sheetId, grade, fromDate);
        } else {
            long vid = older.get(0);
            Map<String, Object> was = jdbc.queryForMap("SELECT rate, to_date, version FROM rate_version WHERE id = ?",
                    vid);
            jdbc.update("UPDATE rate SET rate = ?, to_date = ?, version = ? WHERE sheet_id = ? AND grade = ?"
                    + " AND from_date IS NOT DISTINCT FROM ?", was.get("rate"), was.get("to_date"), was.get("version"),
                    sheetId, grade, fromDate);
            jdbc.update("DELETE FROM rate_version WHERE id = ?", vid);
        }
        jdbc.update("DELETE FROM rate_log WHERE id = (SELECT MAX(id) FROM rate_log WHERE sheet_id = ? AND grade = ?"
                + " AND from_date IS NOT DISTINCT FROM ?)", sheetId, grade, fromDate);
        return true;
    }

    /** An amount times a percent rate divided by 100, rounded to two decimals by the claim's rounding, raised to the
     *  floor when below it (a correction, a negative amount, has no floor); n/a without a rate. */
    static String due(BigDecimal amount, BigDecimal rate, BigDecimal floor, RoundingMode mode) {
        if (rate == null) {
            return NA;
        }
        BigDecimal due = amount.multiply(rate).divide(BigDecimal.valueOf(100)).setScale(2, mode);
        return (floor != null && amount.signum() >= 0 && due.compareTo(floor) < 0 ? floor.setScale(2) : due).toPlainString();
    }

    /** An amount times a percent rate divided by 100, rounded to two decimals by the claim's rounding (no floor);
     *  n/a without a rate. This is the rate figure a statement binds. */
    static String figure(BigDecimal amount, BigDecimal rate, RoundingMode mode) {
        if (rate == null) {
            return NA;
        }
        return amount.multiply(rate).divide(BigDecimal.valueOf(100)).setScale(2, mode).toPlainString();
    }

    /** A claim's figure raised to the floor when below it; a correction (negative amount) takes no floor and n/a
     *  stays n/a. The late charge is worked out on this floored figure. */
    static String floored(String figure, BigDecimal amount, BigDecimal floor) {
        if (NA.equals(figure) || amount.signum() < 0) {
            return figure;
        }
        BigDecimal f = new BigDecimal(figure).setScale(2);
        return (floor != null && f.compareTo(floor) < 0 ? floor.setScale(2) : f).toPlainString();
    }

    /** A claim's live due from its figure (rate figure or the one a statement bound): the figure raised to the floor
     *  when below it — the floor applied first — plus its late charge (worked out on that floored figure). A
     *  correction (negative amount) takes neither floor nor charge; n/a stays n/a. */
    static String liveDue(String figure, BigDecimal amount, BigDecimal floor, BigDecimal lateCharge) {
        String base = floored(figure, amount, floor);
        if (NA.equals(base) || amount.signum() < 0) {
            return base;
        }
        BigDecimal due = new BigDecimal(base).setScale(2);
        if (lateCharge != null) {
            due = due.add(lateCharge);
        }
        return due.toPlainString();
    }

    /** The due a claim of the sheet shows now (its figure plus any late charge), or n/a; null when no such claim. */
    public String currentDue(String sheetId, long claimId) {
        LocalDate today = today(sheetId);
        if (today == null) {
            return null;
        }
        for (Person p : people(sheetId, rates(sheetId), today, periods(sheetId))) {
            for (Claim c : p.claims()) {
                if (c.id() == claimId) {
                    return c.due();
                }
            }
        }
        return null;
    }

    /** The due a claim of the sheet would show today as an open claim bound by no statement: its figure at today's
     *  rates, grades and floor, plus the late charge when past its due-by (a correction takes none), or n/a. */
    public String openDue(String sheetId, long claimId) {
        LocalDate today = today(sheetId);
        Grades grades = grades(sheetId);
        Rates rates = rates(sheetId);
        DatedSettings settings = settings(sheetId);
        LocalDate policyDate = policyDate(sheetId);
        Map<String, LocalDate> byNumber = datesByNumber(sheetId);
        List<String> due = jdbc.query("SELECT person_id, amount, claim_date, corrects, due_by, rate_seq, waived FROM claim"
                + " WHERE id = ? AND sheet_id = ?",
                (rs, n) -> {
                    BigDecimal amount = rs.getBigDecimal("amount").setScale(2);
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    BigDecimal rate = rates.forClaim(rs.getLong("rate_seq"))
                            .on(grades.on(rs.getLong("person_id"), date), date);
                    RoundingMode mode = rounding(settings, roundingDate(date, rs.getString("corrects"), byNumber),
                            policyDate, today);
                    String figure = figure(amount, rate, mode);
                    Date storedDueBy = rs.getDate("due_by");
                    LocalDate dueBy = storedDueBy != null ? storedDueBy.toLocalDate()
                            : date.plusDays(settings.terms(date));
                    // a grade's grace in force on the claim's date pushes back when it goes overdue
                    LocalDate lateFrom = dueBy.plusDays(settings.graceFor(grades.on(rs.getLong("person_id"), date), date));
                    BigDecimal late = lateFrom.isBefore(today) && !NA.equals(figure) && amount.signum() >= 0
                            && !rs.getBoolean("waived")
                            ? lateCharge(new BigDecimal(floored(figure, amount, settings.floor(date))), settings, lateFrom, today, mode) : null;
                    return liveDue(figure, amount, settings.floor(date), late);
                }, claimId, sheetId);
        return due.isEmpty() ? NA : due.get(0);
    }

    /** Fix the due of a just-settled claim of the sheet (null when its grade has no rate: it stays live). */
    public void setSettledDue(String sheetId, long claimId, BigDecimal due) {
        jdbc.update("UPDATE claim SET settled_due = ? WHERE id = ? AND sheet_id = ?", due, claimId, sheetId);
    }

    /**
     * The rate that applies to a claim of the sheet: its person's grade's rate in force on the claim's date, or
     * null when none is.
     */
    public BigDecimal claimRate(String sheetId, long claimId) {
        Grades grades = grades(sheetId);
        Rates rates = rates(sheetId);
        List<BigDecimal> rate = jdbc.query("SELECT person_id, claim_date, rate_seq FROM claim WHERE id = ? AND sheet_id = ?",
                (rs, n) -> {
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    return rates.forClaim(rs.getLong("rate_seq")).on(grades.on(rs.getLong("person_id"), date), date);
                },
                claimId, sheetId);
        return rate.isEmpty() ? null : rate.get(0);
    }

    /**
     * The people of the sheet in the order they were added, each with their claims (newest first), claimed and
     * dues. A claim's due uses the rate in force on its date (a SETTLED claim keeps its frozen figure); due-total
     * is the sum of the counting claims' figures (n/a ones skipped), 0.00 with none — but n/a when the grade in force on
     * the sheet's today has no rate then, no counting SETTLED claim keeps a frozen figure and no counting claim has a
     * due under another grade of theirs or under a rate that has since ended (a claim dated on or before today). A claim uses the person's grade in force on its date. Claimed and due-total count
     * only OPEN and SETTLED claims; claimed also leaves out claims that correct another.
     */
    public List<Person> people(String sheetId, Rates rates, LocalDate today, List<StoredPeriod> periods) {
        Grades grades = grades(sheetId);
        Map<Long, List<Hold>> holds = holds(sheetId);
        Map<Long, LocalDate> retirements = new LinkedHashMap<>();
        jdbc.query("SELECT id, retired_from FROM person WHERE sheet_id = ? AND retired_from IS NOT NULL",
                rs -> {
                    retirements.put(rs.getLong("id"), rs.getDate("retired_from").toLocalDate());
                }, sheetId);
        Map<Long, List<Claim>> claims = new LinkedHashMap<>();
        Map<Long, BigDecimal> claimed = new LinkedHashMap<>();
        Map<Long, BigDecimal> dueSums = new LinkedHashMap<>();
        Map<Long, BigDecimal> settledSums = new LinkedHashMap<>();
        Map<Long, BigDecimal> scoreSettledSums = new LinkedHashMap<>(); // SETTLED claims that correct nothing
        Map<Long, BigDecimal> openSums = new LinkedHashMap<>();
        Map<Long, Map<String, BigDecimal>> periodSums = new LinkedHashMap<>();
        Map<Long, Map<String, BigDecimal>> carriedSums = new LinkedHashMap<>();
        Map<String, Map<Long, BigDecimal>> fixedPeriodDues = fixedPeriodDues(sheetId);
        Map<String, Map<Long, BigDecimal>> fixedPeriodCarried = fixedPeriodCarried(sheetId);
        Map<String, Map<Long, BigDecimal>> openings = openings(sheetId);
        Set<Long> frozen = new HashSet<>();
        Map<Long, Integer> overdueCounts = new LinkedHashMap<>();
        Map<Long, BigDecimal> overdueSums = new LinkedHashMap<>();
        Set<Long> active = new HashSet<>();
        Map<Long, BigDecimal[]> aged = new LinkedHashMap<>();
        LocalDate activeFrom = today.minusDays(29);
        DatedSettings settings = settings(sheetId);
        PolicyVersions policyVersions = policyVersions(sheetId);
        LocalDate policyDate = policyDate(sheetId);
        Map<String, LocalDate> byNumber = datesByNumber(sheetId);
        Map<Long, List<String>> logs = claimLogs(sheetId);
        Map<Long, List<String>> comments = claimComments(sheetId);
        Map<Long, List<String>> lines = claimLines(sheetId);
        Map<Long, List<LoggedStatus>> statusLogs = statusLogs(sheetId);
        Integer reviewSla = reviewSla(sheetId);
        Integer pendingSla = pendingSla(sheetId);
        Map<Long, List<StoredShare>> shares = claimShares(sheetId);
        Map<Long, String> names = new HashMap<>();
        jdbc.query("SELECT id, name FROM person WHERE sheet_id = ?", rs -> {
            names.put(rs.getLong("id"), rs.getString("name"));
        }, sheetId);
        jdbc.query("SELECT id, person_id, amount, claim_date, note, status, number, settled_due, opened_by, stated,"
                + " stated_due, stated_whole, corrects, due_by, deferred_until, proofs, proofs_photo, split_from, locked_by, late_entry, reminded, ref, tags, batch, rate_seq, waived, held, review_assigned FROM claim"
                + " WHERE sheet_id = ? ORDER BY COALESCE(listed, id) DESC, id DESC",
                rs -> {
                    long pid = rs.getLong("person_id");
                    BigDecimal amount = rs.getBigDecimal("amount").setScale(2);
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    String claimGrade = grades.on(pid, date);
                    BigDecimal rate = rates.forClaim(rs.getLong("rate_seq")).on(claimGrade, date);
                    ClaimStatus status = ClaimStatus.valueOf(rs.getString("status"));
                    BigDecimal settledDue = rs.getBigDecimal("settled_due");
                    // a SETTLED claim keeps its frozen figure, and so does one voided after settling
                    BigDecimal fixed = (status == ClaimStatus.SETTLED || status == ClaimStatus.VOID)
                            && settledDue != null ? settledDue.setScale(2) : null;
                    boolean stated = rs.getBoolean("stated");
                    BigDecimal statedDue = rs.getBigDecimal("stated_due");
                    // a statement binds any claim that counts, PENDING included
                    boolean binding = stated;
                    BigDecimal bound = fixed != null ? fixed : binding && statedDue != null ? statedDue.setScale(2) : null;
                    RoundingMode mode = rounding(settings, roundingDate(date, rs.getString("corrects"), byNumber),
                            policyDate, today);
                    String figure = bound != null ? bound.toPlainString() : binding ? NA : figure(amount, rate, mode);
                    Date storedDueBy = rs.getDate("due_by");
                    LocalDate dueBy = storedDueBy != null ? storedDueBy.toLocalDate()
                            : date.plusDays(settings.terms(date));
                    Date storedUntil = rs.getDate("deferred_until");
                    LocalDate deferredUntil = storedUntil == null ? null : storedUntil.toLocalDate();
                    // a deferral takes effect only once no statement binds the claim
                    boolean deferred = !stated && deferred(status, deferredUntil, today);
                    // a grade's grace in force on the claim's date pushes back when it goes overdue
                    LocalDate lateFrom = dueBy.plusDays(settings.graceFor(claimGrade, date));
                    boolean overdue = status.live() && !deferred && lateFrom.isBefore(today);
                    String due = figure;
                    // a claim bound to its due as shown (late charge included) keeps it as it is while bound
                    boolean whole = fixed == null && binding && rs.getBoolean("stated_whole");
                    if (fixed == null && !whole) {
                        // the late charge is worked out on the floored figure (rate figure, or the one a statement
                        // bound before statements bound the whole due): it follows the sheet's today until settling
                        // freezes it in;
                        // the floor in force on the claim's date is applied first, the late charge worked out on
                        // the floored figure; a correction takes neither
                        // a waived claim bears no late charge, whatever its overdue state
                        BigDecimal late = overdue && !NA.equals(figure) && amount.signum() >= 0
                                && !rs.getBoolean("waived")
                                ? lateCharge(new BigDecimal(floored(figure, amount, settings.floor(date))), settings, lateFrom, today, mode) : null;
                        due = liveDue(figure, amount, settings.floor(date), late);
                    }
                    claims.computeIfAbsent(pid, k -> new ArrayList<>()).add(new Claim(rs.getLong("id"),
                            amount.toPlainString(), date.toString(),
                            rs.getString("note"), due,
                            status.name(), rs.getString("number"), rs.getString("opened_by"), stated,
                            periods.stream().filter(p -> p.contains(dueBy)).map(StoredPeriod::name).findFirst()
                                    .orElse(null), dueBy.toString(), overdue, figure,
                            rs.getString("corrects"), List.copyOf(logs.getOrDefault(rs.getLong("id"), List.of())),
                            deferred, deferredUntil == null ? null : deferredUntil.toString(), rs.getInt("proofs"),
                            rs.getString("split_from"), rs.getString("locked_by"), rs.getBoolean("late_entry"),
                            rs.getDate("reminded") == null ? null : rs.getDate("reminded").toLocalDate().toString(),
                            rs.getString("ref"), storedTags(rs.getString("tags")),
                            !deferred && counts(status, retiredOut(retirements.get(pid), status, stated, today)),
                            List.copyOf(comments.getOrDefault(rs.getLong("id"), List.of())),
                            rs.getObject("batch") == null ? null : String.valueOf(rs.getInt("batch")),
                            List.copyOf(lines.getOrDefault(rs.getLong("id"), List.of())),
                            reviewLate(status, statusLogs.getOrDefault(rs.getLong("id"), List.of()), reviewSla, today),
                            rs.getBoolean("waived"),
                            proofsByKind(rs.getInt("proofs"), rs.getInt("proofs_photo")), rs.getBoolean("held"),
                            shareLines(shares.getOrDefault(rs.getLong("id"), List.of()), names),
                            rs.getString("review_assigned"),
                            pendingLate(status, statusLogs.getOrDefault(rs.getLong("id"), List.of()), pendingSla, today),
                            policyVersions.on(date)));
                    // a period counts the claim by the status its log records at the end of the period's last day
                    // (none: added after the end), at the due it shows now; deferral and holds follow the live rules
                    long claimId = rs.getLong("id");
                    // holds (the person's or the claim's) no longer leave a claim out of any total: only retirement does
                    boolean liveHeld = retiredOut(retirements.get(pid), status, stated, today);
                    String shown = due;
                    if (!deferred && !liveHeld && !NA.equals(due)) {
                        periods.stream().filter(p -> p.contains(dueBy)).findFirst().ifPresent(p -> {
                            ClaimStatus atEnd = statusOn(statusLogs.getOrDefault(claimId, List.of()), p.to());
                            if (atEnd != null && atEnd.counts()) {
                                periodSums.computeIfAbsent(pid, k -> new LinkedHashMap<>())
                                        .merge(p.name(), new BigDecimal(shown), BigDecimal::add);
                            }
                        });
                        // carried: into each period starting after the claim's period ended, while the claim was
                        // still OPEN or PENDING (by its log) at the end of that period
                        periods.stream().filter(p -> p.contains(dueBy)).findFirst().ifPresent(own -> {
                            for (StoredPeriod later : periods) {
                                if (own.to().isBefore(later.from())) {
                                    ClaimStatus atEnd = statusOn(statusLogs.getOrDefault(claimId, List.of()),
                                            later.to());
                                    if (atEnd != null && atEnd.live()) {
                                        carriedSums.computeIfAbsent(pid, k -> new LinkedHashMap<>())
                                                .merge(later.name(), new BigDecimal(shown), BigDecimal::add);
                                    }
                                }
                            }
                        });
                    }
                    // a hold (the person's or the claim's) leaves every total alone
                    if (!deferred && counts(status, retiredOut(retirements.get(pid), status, stated, today))) {
                        String correctsNumber = rs.getString("corrects");
                        if (correctsNumber == null || correctsNumber.isBlank()) {
                            claimed.merge(pid, amount, BigDecimal::add); // a correction is left out of claimed
                        }
                    }
                    if (!deferred && counts(status, liveHeld)) {
                        if (status.live() && !date.isBefore(activeFrom) && !date.isAfter(today)) {
                            active.add(pid); // an OPEN or PENDING counting claim dated in the last 30 days
                        }
                        if (status.live() && !NA.equals(due)) {
                            // aged by the days from the claim's date to the sheet's today; a future date is 0 to 30
                            long age = java.time.temporal.ChronoUnit.DAYS.between(date, today);
                            int bucket = age <= 30 ? 0 : age <= 60 ? 1 : 2;
                            BigDecimal[] buckets = aged.computeIfAbsent(pid, k -> new BigDecimal[] {
                                    BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2),
                                    BigDecimal.ZERO.setScale(2) });
                            buckets[bucket] = buckets[bucket].add(new BigDecimal(due));
                        }
                        if (!NA.equals(due)) {
                            // each holder of a share takes their part: the amount x share / 100 x the rate of
                            // the holder's own grade in force on the claim's date / 100, rounded like the claim
                            // (0.00 when their grade has no rate); a settled claim keeps its parts frozen (its
                            // frozen due x share / 100, half to even). The claim's own person keeps the rest.
                            BigDecimal own = new BigDecimal(due);
                            for (StoredShare sh : shares.getOrDefault(rs.getLong("id"), List.of())) {
                                if (!names.containsKey(sh.personId())) {
                                    continue;
                                }
                                BigDecimal part;
                                boolean priced;
                                if (fixed != null) {
                                    part = fixed.multiply(sh.share()).divide(HUNDRED, 2, RoundingMode.HALF_EVEN);
                                    priced = true;
                                } else {
                                    BigDecimal holderRate = rates.forClaim(rs.getLong("rate_seq"))
                                            .on(grades.on(sh.personId(), date), date);
                                    priced = holderRate != null;
                                    part = priced ? amount.multiply(sh.share()).multiply(holderRate)
                                            .divide(HUNDRED.multiply(HUNDRED)).setScale(2, mode)
                                            : BigDecimal.ZERO.setScale(2);
                                }
                                own = own.subtract(part);
                                dueSums.merge(sh.personId(), part, BigDecimal::add);
                                (status == ClaimStatus.SETTLED ? settledSums : openSums)
                                        .merge(sh.personId(), part, BigDecimal::add);
                                if (priced) {
                                    frozen.add(sh.personId()); // a priced part keeps a due-total even without a rate
                                }
                            }
                            dueSums.merge(pid, own, BigDecimal::add);
                            (status == ClaimStatus.SETTLED ? settledSums : openSums)
                                    .merge(pid, own, BigDecimal::add);
                            String correctsOf = rs.getString("corrects");
                            if (status == ClaimStatus.SETTLED && (correctsOf == null || correctsOf.isBlank())) {
                                scoreSettledSums.merge(pid, new BigDecimal(due), BigDecimal::add);
                            }
                        }
                        if (bound != null) {
                            frozen.add(pid);
                        }
                        if (!NA.equals(due) && !claimGrade.equals(grades.on(pid, today))) {
                            frozen.add(pid); // priced under an earlier (or later) grade of theirs that has a rate
                        }
                        if (!NA.equals(due) && !date.isAfter(today)) {
                            frozen.add(pid); // priced under a rate of theirs that has since reached its to-date
                        }
                        if (overdue) {
                            overdueCounts.merge(pid, 1, Integer::sum);
                            if (!NA.equals(due)) {
                                overdueSums.merge(pid, new BigDecimal(due), BigDecimal::add);
                            }
                        }
                    }
                }, sheetId);
        Map<Long, List<String>> pastRetired = pastRetirements(sheetId);
        Map<Long, List<String>> snapshotLines = snapshotLines(sheetId);
        Map<Long, List<String>> statementLines = statementLines(sheetId);
        Map<Long, java.util.TreeMap<LocalDate, Integer>> datedTerms = datedPersonTerms(sheetId);
        Map<Long, java.util.TreeMap<LocalDate, String>> gradeChanges = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, from_date, grade FROM person_grade WHERE sheet_id = ?",
                rs -> {
                    gradeChanges.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.TreeMap<>())
                            .put(rs.getDate("from_date").toLocalDate(), rs.getString("grade"));
                }, sheetId);
        List<Person> people = jdbc.query("SELECT id, name, grade, version, statement_count, statement_total, statement_date,"
                + " retired_from, terms, contact, origin_sheet, tags, flag_reason, flag_until, approver FROM person WHERE sheet_id = ? ORDER BY COALESCE(list_position, id), id",
                (rs, n) -> {
                    long pid = rs.getLong("id");
                    String grade = grades.on(pid, today);
                    Date statementDate = rs.getDate("statement_date");
                    Date retiredFrom = rs.getDate("retired_from");
                    BigDecimal sum = claimed.getOrDefault(pid, BigDecimal.ZERO.setScale(2));
                    BigDecimal dueSum = dueSums.getOrDefault(pid, BigDecimal.ZERO.setScale(2));
                    BigDecimal excess = BigDecimal.ZERO.setScale(2);
                    String dueTotal;
                    if (rates.on(grade, today) == null && !frozen.contains(pid)) {
                        dueTotal = NA; // n/a is not capped
                    } else { // the cap (covering the cuts too) is applied once the pools' cuts are known
                        dueTotal = dueSum.toPlainString();
                    }
                    List<PeriodDue> periodDues = new ArrayList<>();
                    for (StoredPeriod sp : periods) {
                        BigDecimal figure = sp.closed()
                                ? fixedPeriodDues.getOrDefault(sp.name(), Map.of()).getOrDefault(pid,
                                        BigDecimal.ZERO.setScale(2))
                                : periodSums.getOrDefault(pid, Map.of()).getOrDefault(sp.name(),
                                        BigDecimal.ZERO.setScale(2));
                        BigDecimal liveCarried = carriedSums.getOrDefault(pid, Map.of()).getOrDefault(sp.name(),
                                BigDecimal.ZERO.setScale(2)).add(openings.getOrDefault(sp.name(), Map.of())
                                        .getOrDefault(pid, BigDecimal.ZERO.setScale(2)));
                        // a closed period keeps everyone's carried figure as fixed on closing (none: 0.00)
                        BigDecimal carried = !sp.closed() ? liveCarried
                                : fixedPeriodDues.getOrDefault(sp.name(), Map.of()).containsKey(pid)
                                        ? fixedPeriodCarried.getOrDefault(sp.name(), Map.of()).getOrDefault(pid,
                                                liveCarried)
                                        : BigDecimal.ZERO.setScale(2);
                        periodDues.add(new PeriodDue(sp.name(), figure.toPlainString(), carried.toPlainString()));
                    }
                    return new Person(pid, rs.getString("name"), grade, sum.toPlainString(), dueTotal,
                            List.copyOf(claims.getOrDefault(pid, List.of())), rs.getInt("version"),
                            rs.getInt("statement_count"), rs.getString("statement_total"),
                            statementDate == null ? null : statementDate.toLocalDate().toString(),
                            retiredFrom != null, retiredFrom == null ? null : retiredFrom.toLocalDate().toString(),
                            holds.containsKey(pid), overdueCounts.getOrDefault(pid, 0),
                            overdueSums.getOrDefault(pid, BigDecimal.ZERO.setScale(2)).toPlainString(),
                            List.of(), BigDecimal.ZERO.setScale(2).toPlainString(),
                            List.copyOf(holds.getOrDefault(pid, List.of())), excess.toPlainString(),
                            List.copyOf(periodDues), termsOn(datedTerms.get(pid), (Integer) rs.getObject("terms", Integer.class), today),
                            active.contains(pid), agedFigure(aged, pid, 0), agedFigure(aged, pid, 1),
                            agedFigure(aged, pid, 2),
                            settledSums.getOrDefault(pid, BigDecimal.ZERO.setScale(2)).toPlainString(),
                            openSums.getOrDefault(pid, BigDecimal.ZERO.setScale(2)).toPlainString(),
                            rs.getString("contact"), List.of(), false, rs.getString("origin_sheet"),
                            List.copyOf(pastRetired.getOrDefault(pid, List.of())), storedTags(rs.getString("tags")),
                            List.copyOf(snapshotLines.getOrDefault(pid, List.of())),
                            List.copyOf(statementLines.getOrDefault(pid, List.of())),
                            flagShown(rs.getString("flag_reason"), rs.getDate("flag_until"), today),
                            rs.getString("approver"),
                            Person.scoreOf(scoreSettledSums.getOrDefault(pid, BigDecimal.ZERO.setScale(2))
                                    .toPlainString(), overdueCounts.getOrDefault(pid, 0)),
                            Person.timelineOf(gradeChanges.get(pid), claims.getOrDefault(pid, List.of()),
                                    holds.getOrDefault(pid, List.of()), pastRetired.getOrDefault(pid, List.of()),
                                    retiredFrom == null ? null : retiredFrom.toLocalDate().toString()));
                }, sheetId);
        return withPatrons(sheetId, capped(sheetId, people, settings, today), today);
    }

    /** The people with the cap applied: it covers a person's due-total plus their cut total (their cuts across the
     *  sheet's own pools, crews left out, as they stand on its today). The due-total is held to the cap less the cut total (not below 0.00)
     *  and the excess is what the due-total plus the cut total is above the cap. An n/a due-total is not capped.
     *  A person's cap is the one in force on the date of their latest claim that counts (the sheet's today with none). */
    private List<Person> capped(String sheetId, List<Person> people, DatedSettings settings, LocalDate today) {
        Map<Long, BigDecimal> caps = new HashMap<>();
        for (Person p : people) {
            BigDecimal cap = settings.cap(latestCountingDate(p.claims(), today));
            if (cap != null) {
                caps.put(p.id(), cap);
            }
        }
        if (caps.isEmpty()) {
            return people;
        }
        Map<Long, BigDecimal> cuts = new HashMap<>();
        // the sheet's own pools only: a crew, listed as a pool of its name, cuts no one's room under the cap
        for (Pool pool : pools(sheetId, people, pot(sheetId), today, false)) {
            if (pool.crew()) {
                continue;
            }
            for (PoolMember m : pool.members()) {
                if (m.personId() == null || m.pool() != null || m.cut() == null || m.cut().isEmpty()) {
                    continue;
                }
                cuts.merge(m.personId(), new BigDecimal(m.cut()), BigDecimal::add);
            }
        }
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        List<Person> result = new ArrayList<>();
        for (Person p : people) {
            BigDecimal cap = caps.get(p.id());
            if (cap == null || NA.equals(p.dueTotal())) {
                result.add(p);
                continue;
            }
            BigDecimal due = new BigDecimal(p.dueTotal());
            BigDecimal cut = cuts.getOrDefault(p.id(), zero);
            BigDecimal room = cap.subtract(cut).max(zero).setScale(2);
            BigDecimal excess = due.add(cut).subtract(cap).max(zero).setScale(2);
            result.add(due.compareTo(room) > 0 ? p.withDueTotal(room.toPlainString(), excess.toPlainString())
                    : p.withDueTotal(p.dueTotal(), excess.toPlainString()));
        }
        return result;
    }

    /** The date of the latest of the claims that counts, or {@code fallback} when none does. */
    static LocalDate latestCountingDate(List<Claim> claims, LocalDate fallback) {
        LocalDate latest = null;
        for (Claim c : claims) {
            if (c.counting()) {
                LocalDate d = LocalDate.parse(c.date());
                if (latest == null || d.isAfter(latest)) {
                    latest = d;
                }
            }
        }
        return latest == null ? fallback : latest;
    }

    /** A share of a claim held by another person of the sheet. */
    public record StoredShare(long personId, BigDecimal share) {
    }

    /** The shares of the sheet's claims by claim id, each claim's in the order added. */
    public Map<Long, List<StoredShare>> claimShares(String sheetId) {
        Map<Long, List<StoredShare>> shares = new HashMap<>();
        jdbc.query("SELECT claim_id, person_id, share FROM claim_share WHERE sheet_id = ? ORDER BY id", rs -> {
            shares.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>())
                    .add(new StoredShare(rs.getLong("person_id"), rs.getBigDecimal("share").setScale(2)));
        }, sheetId);
        return shares;
    }

    /** The shares of one claim of the sheet, in the order added. */
    public List<StoredShare> claimShares(String sheetId, long claimId) {
        return jdbc.query("SELECT person_id, share FROM claim_share WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                (rs, n) -> new StoredShare(rs.getLong("person_id"), rs.getBigDecimal("share").setScale(2)), sheetId,
                claimId);
    }

    /** Give a person of the sheet a share of a claim. */
    public void addClaimShare(String sheetId, long claimId, long personId, BigDecimal share) {
        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share) VALUES (?, ?, ?, ?)", sheetId,
                claimId, personId, share);
    }

    /** The holders of a claim's shares as {@code <name> <share>}, in the order added (holders gone left out). */
    private static List<String> shareLines(List<StoredShare> shares, Map<Long, String> names) {
        List<String> lines = new ArrayList<>();
        for (StoredShare sh : shares) {
            String name = names.get(sh.personId());
            if (name != null) {
                lines.add(name + " " + sh.share().toPlainString());
            }
        }
        return List.copyOf(lines);
    }

    /** The reason of a flag in force on the sheet's today (on or before its until-date), else null. */
    private static String flagShown(String reason, Date until, LocalDate today) {
        if (reason == null || until == null || today == null || today.isAfter(until.toLocalDate())) {
            return null;
        }
        return reason;
    }

    /** Flag a person of the sheet with a reason until a date, replacing any flag they had. */
    public void setFlag(String sheetId, long personId, String reason, LocalDate until) {
        jdbc.update("UPDATE person SET flag_reason = ?, flag_until = ? WHERE id = ? AND sheet_id = ?", reason,
                Date.valueOf(until), personId, sheetId);
    }

    /** Set (or with null clear) the approver of a person of the sheet. */
    public void setApprover(String sheetId, long personId, String approver) {
        jdbc.update("UPDATE person SET approver = ? WHERE id = ? AND sheet_id = ?", approver, personId, sheetId);
    }

    /** Whether a user (case ignored) is the approver of the person of a claim of the sheet. */
    public boolean claimApprover(String sheetId, long claimId, String user) {
        if (user == null || user.isBlank()) {
            return false;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim c JOIN person p ON p.id = c.person_id"
                + " WHERE c.id = ? AND c.sheet_id = ? AND LOWER(p.approver) = LOWER(?)", Integer.class, claimId,
                sheetId, user.trim());
        return n != null && n > 0;
    }

    /** Whether the person of a claim of the sheet has a flag in force on the sheet's today. */
    public boolean claimPersonFlagged(String sheetId, long claimId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim c JOIN person p ON p.id = c.person_id"
                + " JOIN sheet s ON s.id = c.sheet_id WHERE c.id = ? AND c.sheet_id = ? AND p.flag_reason IS NOT NULL"
                + " AND p.flag_until IS NOT NULL AND s.today <= p.flag_until", Integer.class, claimId, sheetId);
        return n != null && n > 0;
    }

    /** A person's due in one age bucket (0: 0 to 30 days, 1: 31 to 60, 2: 61 or more), 0.00 with none. */
    private static String agedFigure(Map<Long, BigDecimal[]> aged, long pid, int bucket) {
        BigDecimal[] buckets = aged.get(pid);
        return (buckets == null ? BigDecimal.ZERO.setScale(2) : buckets[bucket]).toPlainString();
    }

    /** The people with their patrons (names, sorted) and backing: the patrons' frozen dues of their SETTLED claims
     *  dated within the 90 days up to and including the sheet's today (n/a skipped), 0.00 with none. */
    private List<Person> withPatrons(String sheetId, List<Person> people, LocalDate today) {
        LocalDate backingFrom = today.minusDays(89);
        Set<String> tree = treeNameKeys(sheetId, null);
        Map<Long, Person> byId = new LinkedHashMap<>();
        people.forEach(p -> byId.put(p.id(), p));
        Map<Long, List<Long>> patrons = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, patron_id FROM patron WHERE sheet_id = ? ORDER BY named",
                rs -> {
                    patrons.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(rs.getLong("patron_id"));
                }, sheetId);
        Map<Long, List<String>> aliases = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, alias FROM person_alias WHERE sheet_id = ?",
                rs -> {
                    aliases.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(rs.getString("alias"));
                }, sheetId);
        aliases.values().forEach(a -> a.sort(NAME_ORDER));
        List<Person> result = new ArrayList<>();
        for (Person p : people) {
            List<Person> named = new ArrayList<>();
            for (Long patronId : patrons.getOrDefault(p.id(), List.of())) {
                Person patron = byId.get(patronId);
                if (patron != null) {
                    named.add(patron);
                }
            }
            List<BigDecimal> shares = patronShares(named.size());
            List<Person> sortedPatrons = new ArrayList<>();
            Map<Person, BigDecimal> shareOf = new java.util.IdentityHashMap<>();
            BigDecimal backingExact = BigDecimal.ZERO;
            for (int i = 0; i < named.size(); i++) {
                Person patron = named.get(i);
                BigDecimal share = shares.get(i);
                shareOf.put(patron, share);
                sortedPatrons.add(patron);
                BigDecimal figure = BigDecimal.ZERO;
                for (Claim c : patron.claims()) {
                    if (!"SETTLED".equals(c.status()) || NA.equals(c.due())) {
                        continue;
                    }
                    LocalDate d = LocalDate.parse(c.date());
                    if (!d.isBefore(backingFrom) && !d.isAfter(today)) {
                        figure = figure.add(new BigDecimal(c.due()));
                    }
                }
                backingExact = backingExact.add(figure.multiply(share).divide(HUNDRED));
            }
            BigDecimal backing = backingExact.setScale(2, RoundingMode.HALF_EVEN);
            java.util.Comparator<String> byName = String.CASE_INSENSITIVE_ORDER
                    .thenComparing(java.util.Comparator.naturalOrder());
            sortedPatrons.sort((a, b) -> byName.compare(a.name(), b.name()));
            List<String> names = new ArrayList<>();
            for (Person patron : sortedPatrons) {
                names.add(patron.name() + " (" + patron.grade() + ") " + shareOf.get(patron).toPlainString());
            }
            result.add(new Person(p.id(), p.name(), p.grade(), p.claimed(), p.dueTotal(), p.claims(), p.version(),
                    p.statementCount(), p.statedTotal(), p.statementDate(), p.retired(), p.retiredFrom(), p.held(),
                    p.overdueCount(), p.overdueTotal(), List.copyOf(names), backing.toPlainString(), p.holds(),
                    p.excess(), p.periodDues(), p.terms(), p.active(), p.aged0to30(), p.aged31to60(),
                    p.aged61(), p.settledTotal(), p.openTotal(), p.contact(),
                    aliases.getOrDefault(p.id(), List.of()),
                    clashes(tree, p.name(), aliases.getOrDefault(p.id(), List.of())), p.origin(),
                    p.retirements(), p.tags(), p.snapshots(), p.statements(), p.flag(), p.approver(), p.score(), p.timeline()));
        }
        return result;
    }

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    /** The shares of n patrons in the order they were named: 100.00 split equally, each rounded half to even to two
     *  decimals, the remainder going to the first-named. */
    private static List<BigDecimal> patronShares(int n) {
        List<BigDecimal> shares = new ArrayList<>();
        if (n == 0) {
            return shares;
        }
        BigDecimal each = HUNDRED.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_EVEN);
        BigDecimal first = HUNDRED.subtract(each.multiply(BigDecimal.valueOf(n - 1)));
        shares.add(first.setScale(2));
        for (int i = 1; i < n; i++) {
            shares.add(each);
        }
        return shares;
    }

    /** Whether a person of the sheet already names another as patron. */
    public boolean isPatron(String sheetId, long personId, long patronId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM patron WHERE sheet_id = ? AND person_id = ? AND patron_id = ?", Integer.class,
                sheetId, personId, patronId);
        return n != null && n > 0;
    }

    /** Name another person of the sheet as a patron of a person. */
    public void addPatron(String sheetId, long personId, long patronId) {
        jdbc.update("INSERT INTO patron (sheet_id, person_id, patron_id) VALUES (?, ?, ?)", sheetId, personId,
                patronId);
    }

    /**
     * Merge a person of the sheet into another (see {@link ApplyMerge}): claims (keeping any figure a statement bound),
     * statements, name and aliases, patrons, pool memberships and period figures move to the other; everything else of theirs is dropped with them.
     */
    public void mergePerson(String sheetId, long fromId, long intoId) {
        mergePerson(sheetId, fromId, intoId, true);
    }

    /** Merge as {@link #mergePerson(String, long, long)}, the merged person's name joining the other's aliases only
     *  when {@code aliasName}. */
    private void mergePerson(String sheetId, long fromId, long intoId, boolean aliasName) {
        List<Long> claims = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY COALESCE(listed, id), id", Long.class, sheetId, fromId);
        for (long cid : claims) {
            jdbc.update("UPDATE claim SET person_id = ?, listed = (" + NEXT_LISTED
                    + ") WHERE id = ? AND sheet_id = ?", intoId, sheetId, cid, sheetId);
        }
        mergeStatements(sheetId, fromId, intoId);
        String name = personName(sheetId, fromId);
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId,
                fromId);
        if (aliasName && !aliasInUse(sheetId, name)) {
            addAlias(sheetId, intoId, name);
        }
        List<Long> patrons = jdbc.queryForList("SELECT patron_id FROM patron WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY named", Long.class, sheetId, fromId);
        for (long patronId : patrons) {
            if (patronId != intoId && patronId != fromId && !isPatron(sheetId, intoId, patronId)) {
                addPatron(sheetId, intoId, patronId);
            }
        }
        List<Long> naming = jdbc.queryForList("SELECT person_id FROM patron WHERE sheet_id = ? AND patron_id = ?"
                + " ORDER BY person_id", Long.class, sheetId, fromId);
        for (long personId : naming) {
            if (personId != intoId && personId != fromId && !isPatron(sheetId, personId, intoId)) {
                addPatron(sheetId, personId, intoId);
            }
        }
        jdbc.update("DELETE FROM patron WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", sheetId, fromId,
                fromId);
        // shares the person held pass to the other, unless the other owns the claim or already holds a share of it
        jdbc.update("UPDATE claim_share s SET person_id = ? WHERE sheet_id = ? AND person_id = ?"
                + " AND NOT EXISTS (SELECT 1 FROM claim_share o WHERE o.claim_id = s.claim_id AND o.person_id = ?)"
                + " AND NOT EXISTS (SELECT 1 FROM claim c WHERE c.id = s.claim_id AND c.person_id = ?)",
                intoId, sheetId, fromId, intoId, intoId);
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND (person_id = ? OR (person_id = ? AND claim_id IN"
                + " (SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?)))", sheetId, fromId, intoId, sheetId,
                intoId);
        List<Object[]> memberships = jdbc.query("SELECT pool_id, share FROM pool_member WHERE sheet_id = ?"
                + " AND person_id = ? ORDER BY id", (rs, n) -> new Object[] { rs.getLong("pool_id"),
                        rs.getBigDecimal("share") }, sheetId, fromId);
        for (Object[] m : memberships) {
            long poolId = (Long) m[0];
            BigDecimal share = (BigDecimal) m[1];
            if (isPoolMember(poolId, intoId)) {
                jdbc.update("UPDATE pool_member SET share = share + ? WHERE pool_id = ? AND person_id = ?", share,
                        poolId, intoId);
            } else {
                jdbc.update("UPDATE pool_member SET person_id = ? WHERE pool_id = ? AND person_id = ?", intoId, poolId,
                        fromId);
            }
        }
        List<Object[]> periodDues = jdbc.query("SELECT period_name, due_total, carried FROM person_period_due"
                + " WHERE sheet_id = ? AND person_id = ?", (rs, n) -> new Object[] { rs.getString("period_name"),
                        rs.getBigDecimal("due_total"), rs.getBigDecimal("carried") }, sheetId, fromId);
        for (Object[] pd : periodDues) {
            String period = (String) pd[0];
            int added = jdbc.update("UPDATE person_period_due SET due_total = due_total + ?,"
                    + " carried = CASE WHEN carried IS NULL OR CAST(? AS DECIMAL(19, 2)) IS NULL THEN carried ELSE carried + CAST(? AS DECIMAL(19, 2)) END"
                    + " WHERE sheet_id = ? AND period_name = ? AND person_id = ?", pd[1], pd[2], pd[2], sheetId,
                    period, intoId);
            if (added == 0) {
                jdbc.update("UPDATE person_period_due SET person_id = ? WHERE sheet_id = ? AND period_name = ?"
                        + " AND person_id = ?", intoId, sheetId, period, fromId);
            }
        }
        List<Object[]> fromOpenings = jdbc.query("SELECT period_name, amount FROM person_opening"
                + " WHERE sheet_id = ? AND person_id = ?", (rs, n) -> new Object[] { rs.getString("period_name"),
                        rs.getBigDecimal("amount") }, sheetId, fromId);
        for (Object[] o : fromOpenings) {
            addOpening(sheetId, intoId, (String) o[0], (BigDecimal) o[1]);
        }
        // crews: the crews the person leads are led by the other (who leaves them as a member); the person's
        // memberships pass to the other where the other is neither the lead nor already a member
        jdbc.update("UPDATE crew SET lead_id = ? WHERE sheet_id = ? AND lead_id = ?", intoId, sheetId, fromId);
        jdbc.update("DELETE FROM crew_member WHERE sheet_id = ? AND person_id = ? AND crew_id IN"
                + " (SELECT id FROM crew WHERE sheet_id = ? AND lead_id = ?)", sheetId, intoId, sheetId, intoId);
        jdbc.update("UPDATE crew_member m SET person_id = ? WHERE sheet_id = ? AND person_id = ?"
                + " AND NOT EXISTS (SELECT 1 FROM crew_member o WHERE o.crew_id = m.crew_id AND o.person_id = ?)"
                + " AND NOT EXISTS (SELECT 1 FROM crew c WHERE c.id = m.crew_id AND c.lead_id = ?)",
                intoId, sheetId, fromId, intoId, intoId);
        jdbc.update("UPDATE plan SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
        for (String table : List.of("crew_member", "pool_member", "person_period_due", "person_opening", "person_alias", "person_grade", "person_terms", "person_hold",
                "person_watch", "person_statement", "person_retirement", "person_snapshot")) {
            jdbc.update("DELETE FROM " + table + " WHERE sheet_id = ? AND person_id = ?", sheetId, fromId);
        }
        jdbc.update("DELETE FROM person WHERE id = ? AND sheet_id = ?", fromId, sheetId);
        touchPerson(sheetId, intoId);
    }

    /**
     * Combine the statements of a person of the sheet with another's on a merge: the other's count becomes their own
     * plus the person's, the person's statements come first in the other's history (so the other's last statement
     * stays the last), and the other's last statement stays theirs — or, having none, becomes the person's.
     */
    private void mergeStatements(String sheetId, long fromId, long intoId) {
        int fromCount = statementCount(sheetId, fromId);
        int intoCount = statementCount(sheetId, intoId);
        if (fromCount == 0) {
            return;
        }
        // shift the other's history after the person's (through negatives, so no two rows share a number on the way)
        jdbc.update("UPDATE person_statement SET seq = -(seq + CAST(? AS INT)) WHERE sheet_id = ? AND person_id = ?",
                fromCount, sheetId, intoId);
        jdbc.update("UPDATE person_statement SET seq = -seq WHERE sheet_id = ? AND person_id = ? AND seq < 0",
                sheetId, intoId);
        jdbc.update("UPDATE person_statement SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId,
                fromId);
        if (intoCount == 0) {
            jdbc.update("UPDATE person SET statement_count = ?, statement_total = (SELECT f.statement_total FROM person"
                    + " f WHERE f.id = ? AND f.sheet_id = ?), statement_date = (SELECT f.statement_date FROM person f"
                    + " WHERE f.id = ? AND f.sheet_id = ?) WHERE id = ? AND sheet_id = ?", fromCount, fromId, sheetId,
                    fromId, sheetId, intoId, sheetId);
        } else {
            jdbc.update("UPDATE person SET statement_count = statement_count + CAST(? AS INT)"
                    + " WHERE id = ? AND sheet_id = ?", fromCount, intoId, sheetId);
        }
    }

    /**
     * Transfer a person of one sheet to another and merge them there into a person of that sheet (see
     * {@link ApplyTransfer}): they arrive as {@link #transferPerson} has them arrive, then are merged as
     * {@link #mergePerson} merges. Their name and aliases join the other's aliases, skipping any the other already has
     * exactly (or as their name) and any that, ignoring case, another person of that sheet has as a name or alias.
     */
    public void transferAndMergePerson(String fromSheet, long personId, String toSheet, long intoId) {
        String name = personName(fromSheet, personId);
        List<String> joining = new ArrayList<>();
        joining.add(name);
        joining.addAll(personAliases(fromSheet, personId));
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ?", fromSheet, personId);
        // the person passes through the other sheet under a name no one can have there (theirs may differ from the
        // other's only by case), and leaves it on the merge; their name joins the other's aliases below
        jdbc.update("UPDATE person SET name = ? WHERE id = ? AND sheet_id = ?", "~transferring~" + personId, personId,
                fromSheet);
        transferPerson(fromSheet, personId, toSheet);
        mergePerson(toSheet, personId, intoId, false);
        String intoName = personName(toSheet, intoId);
        for (String alias : joining) {
            if (alias.equals(intoName) || personAliases(toSheet, intoId).contains(alias)) {
                continue;
            }
            Integer others = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND id <> ?"
                    + " AND name_key = LOWER(?)", Integer.class, toSheet, intoId, alias);
            Integer otherAliases = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ?"
                    + " AND person_id <> ? AND alias_key = LOWER(?)", Integer.class, toSheet, intoId, alias);
            if ((others == null || others == 0) && (otherAliases == null || otherAliases == 0)) {
                addAlias(toSheet, intoId, alias);
            }
        }
        touchPerson(toSheet, intoId);
    }

    /** The sheet a person of the sheet last arrived from by transfer; null when they never arrived by transfer. */
    public String originSheet(String sheetId, long personId) {
        List<String> r = jdbc.queryForList("SELECT origin_sheet FROM person WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, personId);
        return r.isEmpty() ? null : r.get(0);
    }

    /** The sheet-today on which a person of the sheet last arrived on it by transfer; null when never. */
    public java.time.LocalDate transferredOn(String sheetId, long personId) {
        List<java.sql.Date> r = jdbc.queryForList("SELECT transferred_on FROM person WHERE sheet_id = ? AND id = ?",
                java.sql.Date.class, sheetId, personId);
        return r.isEmpty() || r.get(0) == null ? null : r.get(0).toLocalDate();
    }

    /** Whether anyone on the sheet has this name or alias, ignoring case. */
    public boolean nameOrAliasInUse(String sheetId, String name) {
        return nameInUse(sheetId, name, null);
    }

    /** The aliases of a person of the sheet, in the order they were given. */
    public List<String> personAliases(String sheetId, long personId) {
        return jdbc.queryForList("SELECT alias FROM person_alias WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                String.class, sheetId, personId);
    }

    /**
     * Transfer a person of one sheet to another (see {@link ApplyTransfer}). The person, their grades, aliases and
     * claims (with their logs and comments) and statements move to the other sheet, keeping their ids; their claims keep
     * any figure a statement bound and lose their references, batches and locks, and each that had a number takes the other sheet's next
     * one, in the order they were opened (the sheet's today when opened, then the order added); they are listed on
     * the other sheet in the order they were listed here. Their holds, watches, period figures, patron
     * links and pool memberships are dropped.
     */
    public void transferPerson(String fromSheet, long personId, String toSheet) {
        List<Map<String, Object>> claims = jdbc.queryForList("SELECT id, number, corrects, split_from, tags FROM claim"
                + " WHERE sheet_id = ? AND person_id = ? ORDER BY COALESCE(listed, id), id", fromSheet, personId);
        for (String table : List.of("patron")) {
            jdbc.update("DELETE FROM " + table + " WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", fromSheet,
                    personId, personId);
        }
        // shares the person holds, and those of their claims, are dropped
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND (person_id = ? OR claim_id IN"
                + " (SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?))", fromSheet, personId, fromSheet,
                personId);
        jdbc.update("DELETE FROM plan_made WHERE sheet_id = ? AND plan_id IN (SELECT id FROM plan WHERE sheet_id = ?"
                + " AND person_id = ?)", fromSheet, fromSheet, personId);
        jdbc.update("DELETE FROM plan_change WHERE sheet_id = ? AND plan_id IN (SELECT id FROM plan WHERE sheet_id = ?"
                + " AND person_id = ?)", fromSheet, fromSheet, personId);
        jdbc.update("DELETE FROM plan_pause WHERE sheet_id = ? AND plan_id IN (SELECT id FROM plan WHERE sheet_id = ?"
                + " AND person_id = ?)", fromSheet, fromSheet, personId);
        jdbc.update("DELETE FROM plan WHERE sheet_id = ? AND person_id = ?", fromSheet, personId);
        jdbc.update("UPDATE crew SET lead_id = NULL WHERE sheet_id = ? AND lead_id = ?", fromSheet, personId);
        for (String table : List.of("crew_member", "pool_member", "person_period_due", "person_opening", "person_hold", "person_watch")) {
            jdbc.update("DELETE FROM " + table + " WHERE sheet_id = ? AND person_id = ?", fromSheet, personId);
        }
        String personTags = jdbc.queryForObject("SELECT tags FROM person WHERE id = ? AND sheet_id = ?", String.class,
                personId, fromSheet);
        for (String tag : storedTags(personTags)) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", toSheet, tag);
        }
        jdbc.update("UPDATE person SET sheet_id = ?, origin_sheet = ?, transferred_on = (SELECT today FROM sheet"
                + " WHERE id = ?) WHERE id = ? AND sheet_id = ?", toSheet, fromSheet, toSheet, personId, fromSheet);
        jdbc.update("UPDATE person_statement SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet,
                fromSheet, personId);
        jdbc.update("UPDATE person_grade SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet,
                personId);
        jdbc.update("UPDATE person_terms SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet,
                personId);
        jdbc.update("UPDATE person_alias SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet, fromSheet,
                personId);
        jdbc.update("UPDATE person_retirement SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet,
                fromSheet, personId);
        jdbc.update("UPDATE person_snapshot SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheet,
                fromSheet, personId);
        for (Map<String, Object> c : claims) {
            long cid = ((Number) c.get("ID")).longValue();
            jdbc.update("UPDATE claim SET sheet_id = ?, ref = NULL, batch = NULL,"
                    + " locked_by = NULL, listed = (" + NEXT_LISTED + ") WHERE id = ? AND sheet_id = ?", toSheet,
                    toSheet, cid, fromSheet);
            jdbc.update("UPDATE claim_log SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheet, fromSheet,
                    cid);
            jdbc.update("UPDATE claim_comment SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheet,
                    fromSheet, cid);
            jdbc.update("UPDATE claim_line SET sheet_id = ? WHERE sheet_id = ? AND claim_id = ?", toSheet,
                    fromSheet, cid);
            List<String> tags = storedTags((String) c.get("TAGS"));
            for (String tag : tags) {
                jdbc.update("MERGE INTO sheet_tag (sheet_id, tag) KEY (sheet_id, tag) VALUES (?, ?)", toSheet, tag);
            }
        }
        // renumber the numbered claims on the other sheet, in the order they were opened
        Map<Long, LocalDate> openedOn = new HashMap<>();
        jdbc.query("SELECT l.claim_id, MIN(l.log_date) AS opened FROM claim_log l JOIN claim c ON c.id = l.claim_id"
                + " WHERE l.sheet_id = ? AND c.person_id = ? AND l.status = 'OPEN' GROUP BY l.claim_id", rs -> {
                    openedOn.put(rs.getLong("claim_id"), rs.getDate("opened").toLocalDate());
                }, toSheet, personId);
        List<Map<String, Object>> numbered = new ArrayList<>(claims.stream().filter(c -> c.get("NUMBER") != null)
                .toList());
        numbered.sort(java.util.Comparator
                .comparing((Map<String, Object> c) -> openedOn.getOrDefault(((Number) c.get("ID")).longValue(),
                        LocalDate.MAX))
                .thenComparingLong(c -> ((Number) c.get("ID")).longValue()));
        Map<String, String> renumbered = new HashMap<>();
        for (Map<String, Object> c : numbered) {
            String old = c.get("NUMBER").toString();
            renumbered.put(old, numberClaim(toSheet, ((Number) c.get("ID")).longValue()));
        }
        for (Map<String, Object> c : claims) {
            Object corrects = c.get("CORRECTS");
            Object splitFrom = c.get("SPLIT_FROM");
            if (corrects != null || splitFrom != null) {
                jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ? AND sheet_id = ?",
                        corrects == null ? null : renumbered.getOrDefault(corrects.toString(), corrects.toString()),
                        splitFrom == null ? null : renumbered.getOrDefault(splitFrom.toString(), splitFrom.toString()),
                        ((Number) c.get("ID")).longValue(), toSheet);
            }
        }
        touchPerson(toSheet, personId);
    }

    /** Whether a claim is deferred now: deferred (when OPEN) until a date after the sheet's today; a claim voided while
     *  deferred keeps its deferral. From that date on it is a claim like any other. */
    public static boolean deferred(ClaimStatus status, LocalDate deferredUntil, LocalDate today) {
        return deferredUntil != null && deferredUntil.isAfter(today);
    }

    /** Whether a claim of the sheet is deferred on the sheet's today (a claim a statement binds is not, until the
     *  binding ends). */
    public boolean isDeferred(String sheetId, long claimId) {
        LocalDate today = today(sheetId);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT status, deferred_until, stated FROM claim WHERE id = ?"
                + " AND sheet_id = ?", claimId, sheetId);
        if (rows.isEmpty() || today == null) {
            return false;
        }
        if (Boolean.TRUE.equals(rows.get(0).get("STATED"))) {
            return false; // bound by a statement: the deferral waits until the binding ends
        }
        Object until = rows.get(0).get("DEFERRED_UNTIL");
        return deferred(ClaimStatus.valueOf((String) rows.get(0).get("STATUS")),
                until == null ? null : ((Date) until).toLocalDate(), today);
    }

    /** Remind an OPEN or PENDING claim of the sheet on the sheet's today (checked in the same update); false when it is
     *  not OPEN or PENDING or was already reminded on that day. */
    public boolean remindClaim(String sheetId, long claimId) {
        return jdbc.update("UPDATE claim SET reminded = (SELECT today FROM sheet WHERE id = ?) WHERE id = ? AND sheet_id = ?"
                + " AND status IN ('OPEN', 'PENDING') AND (reminded IS NULL OR reminded <> (SELECT today FROM sheet WHERE id = ?))",
                sheetId, claimId, sheetId, sheetId) == 1;
    }

    /** Waive the late charge of an OPEN or PENDING claim of the sheet (checked in the same update); false when it is
     *  in another status or already waived. */
    public boolean waiveClaim(String sheetId, long claimId) {
        return jdbc.update("UPDATE claim SET waived = TRUE WHERE id = ? AND sheet_id = ?"
                + " AND status IN ('OPEN', 'PENDING') AND waived = FALSE", claimId, sheetId) == 1;
    }

    /** Assign a REVIEW claim of the sheet to a user (checked in the same update); false when it is not REVIEW. */
    public boolean setReviewAssigned(String sheetId, long claimId, String user) {
        return jdbc.update("UPDATE claim SET review_assigned = ? WHERE id = ? AND sheet_id = ? AND status = 'REVIEW'",
                user, claimId, sheetId) > 0;
    }

    /** Toggle the hold of an OPEN or PENDING claim of the sheet; true when it is now held. */
    public boolean toggleClaimHeld(String sheetId, long claimId) {
        jdbc.update("UPDATE claim SET held = NOT held WHERE id = ? AND sheet_id = ? AND status IN ('OPEN', 'PENDING')",
                claimId, sheetId);
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT held FROM claim WHERE id = ? AND sheet_id = ?",
                Boolean.class, claimId, sheetId));
    }

    /** Defer an OPEN claim of the sheet until a date (checked in the same update); false when it is not OPEN. */
    public boolean deferClaim(String sheetId, long claimId, LocalDate until) {
        return jdbc.update("UPDATE claim SET deferred_until = ?, deferred_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE id = ? AND sheet_id = ? AND status = 'OPEN'", Date.valueOf(until), sheetId, claimId, sheetId) == 1;
    }

    /** A claim's proofs count per kind (receipt, photo): photos as counted, the rest receipts. */
    static Map<String, Integer> proofsByKind(int proofs, int photos) {
        Map<String, Integer> byKind = new java.util.LinkedHashMap<>();
        byKind.put(ProofKinds.RECEIPT, proofs - photos);
        byKind.put(ProofKinds.PHOTO, photos);
        return byKind;
    }

    /** A claim's proofs count per kind (receipt, photo). */
    public Map<String, Integer> proofsByKind(String sheetId, long claimId) {
        return jdbc.queryForObject("SELECT proofs, proofs_photo FROM claim WHERE id = ? AND sheet_id = ?",
                (rs, n) -> proofsByKind(rs.getInt("proofs"), rs.getInt("proofs_photo")), claimId, sheetId);
    }

    /** Raise the proofs count of a DRAFT, OPEN or PENDING claim of the sheet by one (checked in the same update); the
     *  new count, or -1 when the claim's status does not allow it. */
    public int addProof(String sheetId, long claimId) {
        return addProof(sheetId, claimId, ProofKinds.RECEIPT);
    }

    /** Raise the proofs count of a DRAFT, OPEN or PENDING claim of the sheet by one proof of the kind (receipt or
     *  photo); the new count, or -1 when the claim's status does not allow it. */
    public int addProof(String sheetId, long claimId, String kind) {
        int photo = ProofKinds.PHOTO.equals(kind) ? 1 : 0;
        if (jdbc.update("UPDATE claim SET proofs = proofs + 1, proofs_photo = proofs_photo + ? WHERE id = ? AND sheet_id = ?"
                + " AND status IN ('DRAFT', 'OPEN', 'PENDING')", photo, claimId, sheetId) != 1) {
            return -1;
        }
        return proofs(sheetId, claimId);
    }

    /** The proofs count of a claim of the sheet. */
    public int proofs(String sheetId, long claimId) {
        Integer n = jdbc.queryForObject("SELECT proofs FROM claim WHERE id = ? AND sheet_id = ?", Integer.class,
                claimId, sheetId);
        return n == null ? 0 : n;
    }

    /** Whether a claim in this status counts in the live totals, given whether its person's retirement leaves it
     *  out: a left-out claim does not count. (A hold, the person's or the claim's, never leaves a claim out.) */
    public static boolean counts(ClaimStatus status, boolean leftOut) {
        return status.counts() && !leftOut;
    }

    /** Whether a claim is left out of the live totals by its person's retirement: OPEN (or PENDING), not bound by a
     *  statement, and the sheet's today on or after the retirement date. */
    public static boolean retiredOut(LocalDate retiredFrom, ClaimStatus status, boolean stated, LocalDate today) {
        if (retiredFrom == null || today == null || today.isBefore(retiredFrom)) {
            return false;
        }
        return status.live() && !stated;
    }

    /** The holds of the people of the sheet, by person id, each person's oldest first. */
    public Map<Long, List<Hold>> holds(String sheetId) {
        Map<Long, List<Hold>> holds = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    Date to = rs.getDate("to_date");
                    holds.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>()).add(new Hold(
                            rs.getDate("from_date").toLocalDate().toString(),
                            to == null ? null : to.toLocalDate().toString()));
                }, sheetId);
        return holds;
    }

    /** Add a hold to a person of the sheet, from a date to an optional one. */
    public void addHold(String sheetId, long personId, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date, made_on) VALUES (?, ?, ?, ?,"
                + " (SELECT today FROM sheet WHERE id = ?))", sheetId, personId, Date.valueOf(from),
                to == null ? null : Date.valueOf(to), sheetId);
    }

    /** Whether the user (ignoring case) watches the person of the sheet. */
    public boolean isWatching(String sheetId, long personId, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_watch WHERE sheet_id = ? AND person_id = ?"
                + " AND user_key = LOWER(?)", Integer.class, sheetId, personId, user);
        return n != null && n > 0;
    }

    public void watch(String sheetId, long personId, String user) {
        jdbc.update("INSERT INTO person_watch (sheet_id, person_id, user_name) VALUES (?, ?, ?)", sheetId, personId,
                user);
    }

    public void unwatch(String sheetId, long personId, String user) {
        jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ? AND user_key = LOWER(?)", sheetId,
                personId, user);
    }

    /** The users watching each person of the sheet, by person id, in the order they started watching. */
    public Map<Long, List<String>> watchers(String sheetId) {
        Map<Long, List<String>> watchers = new java.util.LinkedHashMap<>();
        jdbc.query("SELECT person_id, user_name FROM person_watch WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    watchers.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(rs.getString("user_name"));
                }, sheetId);
        return watchers;
    }

    /** The users watching the person a claim of the sheet belongs to, in the order they started watching. */
    public List<String> claimWatchers(String sheetId, long claimId) {
        return jdbc.queryForList("SELECT w.user_name FROM person_watch w JOIN claim c ON c.person_id = w.person_id"
                + " AND c.sheet_id = w.sheet_id WHERE c.id = ? AND c.sheet_id = ? ORDER BY w.id", String.class,
                claimId, sheetId);
    }

    public boolean personExists(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, personId, sheetId);
        return n != null && n > 0;
    }

    /** The name of a person of the sheet. */
    public String personName(String sheetId, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE id = ? AND sheet_id = ?", String.class,
                personId, sheetId);
    }

    /** The name of the person a claim of the sheet belongs to. */
    public String claimPersonName(String sheetId, long claimId) {
        return jdbc.queryForObject(
                "SELECT p.name FROM claim c JOIN person p ON p.id = c.person_id WHERE c.id = ? AND c.sheet_id = ?",
                String.class, claimId, sheetId);
    }

    public long addClaim(String sheetId, long personId, BigDecimal amount, LocalDate date, String note) {
        return addClaim(sheetId, personId, amount, date, note, null);
    }

    /** The status logs of the claims of the sheet, by claim id: each line {@code <STATUS> by <user> on <date>
     *  due=<due>}, oldest first. */
    private Map<Long, List<String>> claimLogs(String sheetId) {
        Map<Long, List<String>> logs = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status, by_user, log_date, due FROM claim_log WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    logs.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>()).add(rs.getString("status")
                            + " by " + rs.getString("by_user") + " on " + rs.getDate("log_date").toLocalDate()
                            + " due=" + rs.getString("due"));
                }, sheetId);
        return logs;
    }

    /** The comments of the claims of the sheet, by claim id: each line {@code <user> on <date>: <text>}, oldest
     *  first. */
    private Map<Long, List<String>> claimComments(String sheetId) {
        Map<Long, List<String>> comments = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, by_user, comment_date, text FROM claim_comment WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    comments.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>()).add(
                            rs.getString("by_user") + " on " + rs.getDate("comment_date").toLocalDate() + ": "
                                    + rs.getString("text"));
                }, sheetId);
        return comments;
    }

    /** The lines of the claims of the sheet, by claim id: each {@code <label> <qty> x <unit>}, in the order added. */
    private Map<Long, List<String>> claimLines(String sheetId) {
        Map<Long, List<String>> lines = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, label, qty, unit FROM claim_line WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    lines.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>()).add(rs.getString("label")
                            + " " + rs.getInt("qty") + " x " + rs.getBigDecimal("unit").setScale(2).toPlainString());
                }, sheetId);
        return lines;
    }

    /** The quantities times the unit amounts of a claim's lines added up, or null when it has no lines. */
    public BigDecimal claimLineTotal(String sheetId, long claimId) {
        BigDecimal total = jdbc.queryForObject(
                "SELECT SUM(qty * unit) FROM claim_line WHERE sheet_id = ? AND claim_id = ?", BigDecimal.class,
                sheetId, claimId);
        return total == null ? null : total.setScale(2, java.math.RoundingMode.HALF_EVEN);
    }

    /** Add a line to a DRAFT claim of the sheet and set its amount to its lines' total: the new amount, or null (and
     *  nothing written) when that total would be too large an amount. */
    public BigDecimal addClaimLine(String sheetId, long claimId, String label, int qty, BigDecimal unit) {
        BigDecimal was = claimLineTotal(sheetId, claimId);
        BigDecimal total = (was == null ? BigDecimal.ZERO : was).add(unit.multiply(BigDecimal.valueOf(qty)))
                .setScale(2);
        if (total.compareTo(new BigDecimal("1000000000000")) >= 0) {
            return null;
        }
        jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit) VALUES (?, ?, ?, ?, ?)", sheetId,
                claimId, label, qty, unit);
        jdbc.update("UPDATE claim SET amount = ? WHERE id = ? AND sheet_id = ?", total, claimId, sheetId);
        return total;
    }

    /** Add a comment to a claim of the sheet, by a user, on the sheet's today. */
    public void addComment(String sheetId, long claimId, String user, String text) {
        jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, comment_date, text) VALUES (?, ?, ?, ?, ?)",
                sheetId, claimId, user == null ? "" : user.trim(), Date.valueOf(today(sheetId)), text);
    }

    /** A status a claim's log records, with the sheet's today when it was taken. */
    private record LoggedStatus(ClaimStatus status, LocalDate on) {
    }

    /** The status logs of the claims of the sheet, by claim id, oldest first. */
    private Map<Long, List<LoggedStatus>> statusLogs(String sheetId) {
        Map<Long, List<LoggedStatus>> logs = new java.util.HashMap<>();
        jdbc.query("SELECT claim_id, status, log_date FROM claim_log WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    logs.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>()).add(new LoggedStatus(
                            ClaimStatus.valueOf(rs.getString("status")), rs.getDate("log_date").toLocalDate()));
                }, sheetId);
        return logs;
    }

    /** The status each claim of the sheet had at the end of a day, as its log records it, by claim id (a claim whose
     *  log has none then is left out). */
    public Map<Long, ClaimStatus> statusesOn(String sheetId, LocalDate day) {
        Map<Long, ClaimStatus> out = new java.util.HashMap<>();
        statusLogs(sheetId).forEach((cid, log) -> {
            ClaimStatus status = statusOn(log, day);
            if (status != null) {
                out.put(cid, status);
            }
        });
        return out;
    }

    /** The status a claim had at the end of a day, as its log records it (the latest entry dated on or before the
     *  day); null when the log has none then (the claim was added after). */
    private static ClaimStatus statusOn(List<LoggedStatus> log, LocalDate day) {
        ClaimStatus status = null;
        for (LoggedStatus l : log) {
            if (!l.on().isAfter(day)) {
                status = l.status();
            }
        }
        return status;
    }

    /** The sheet's today on which a claim of the sheet was (last) settled, as its status log records it; null when
     *  its log records no settling. */
    public LocalDate settledOn(String sheetId, long claimId) {
        List<Date> on = jdbc.query("SELECT log_date FROM claim_log WHERE sheet_id = ? AND claim_id = ?"
                + " AND status = 'SETTLED' ORDER BY id DESC", (rs, n) -> rs.getDate("log_date"), sheetId, claimId);
        return on.isEmpty() ? null : on.get(0).toLocalDate();
    }

    /** The sheet's today on which a claim of the sheet last moved to a status, as its status log records it; null
     *  when its log records no such move. */
    public LocalDate loggedOn(String sheetId, long claimId, ClaimStatus status) {
        List<Date> on = jdbc.query("SELECT log_date FROM claim_log WHERE sheet_id = ? AND claim_id = ?"
                + " AND status = ? ORDER BY id DESC", (rs, n) -> rs.getDate("log_date"), sheetId, claimId,
                status.name());
        return on.isEmpty() ? null : on.get(0).toLocalDate();
    }

    /** Log the status a claim of the sheet now has, by a user, on the sheet's today, with the due it shows now. */
    public void logClaimStatus(String sheetId, long claimId, String user) {
        String due = currentDue(sheetId, claimId);
        jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, log_date, due)"
                + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, claimId, claimStatus(sheetId, claimId).name(),
                user == null ? "" : user.trim(), Date.valueOf(today(sheetId)), due == null ? NA : due);
    }

    /** Add a claim; {@code corrects} is the number of the SETTLED claim a correction corrects (null for none). */
    public long addClaim(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String corrects) {
        return addClaim(sheetId, personId, amount, date, note, corrects, (String) null);
    }

    /** Add a claim with an external reference (null for none). */
    public long addClaim(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String corrects,
            String ref) {
        long cid = addClaim(sheetId, personId, amount, date, note, corrects,
                inSoftClosedPeriod(sheetId, dueByFor(sheetId, personId, date)));
        if (ref != null) {
            jdbc.update("UPDATE claim SET ref = ? WHERE id = ? AND sheet_id = ?", ref, cid, sheetId);
        }
        return cid;
    }

    /** Whether a claim of the sheet (not {@code exceptId}) already has this external reference, ignoring case. */
    public boolean refInUse(String sheetId, String ref, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND LOWER(ref) = LOWER(?) AND (? IS NULL OR id <> ?)",
                Integer.class, sheetId, ref, exceptId, exceptId);
        return n != null && n > 0;
    }

    /** Refuse an external reference (null: none) another claim of the sheet (not {@code exceptId}) already has. */
    public void checkRef(String sheetId, String ref, Long exceptId) throws InvalidClaimException {
        if (ref != null && refInUse(sheetId, ref, exceptId)) {
            throw new InvalidClaimException("The reference " + ref + " is already used on this sheet");
        }
    }

    /** Add a claim, marked a late entry (added while its period is soft-closed) or not. */
    public long addClaim(String sheetId, long personId, BigDecimal amount, LocalDate date, String note, String corrects,
            boolean lateEntry) {
        // the due-by is fixed now: the claim's date plus the terms in force on the day it is created (the sheet's
        // today): the person's own terms, else the terms of the grade they have that day, else the sheet's
        int terms = termsFor(sheetId, personId, date);
        LocalDate dueBy = businessDaysAfter(date, terms, holidaySet(sheetId));
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, corrects, due_by, late_entry, due_terms,"
                            + " listed) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, (" + NEXT_LISTED + "))", new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, note);
            ps.setString(6, corrects);
            ps.setDate(7, Date.valueOf(dueBy));
            ps.setBoolean(8, lateEntry);
            ps.setInt(9, terms);
            ps.setString(10, sheetId);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    /** The sheet's next place in the claim lists: after every claim of the sheet listed so far. */
    private static final String NEXT_LISTED =
            "SELECT COALESCE(MAX(COALESCE(listed, id)), 0) + 1 FROM claim WHERE sheet_id = ?";

    /**
     * Move a claim of the sheet from one person to another, only while it is still theirs and in one of
     * {@code allowed} (checked in the same update): it is unbound from any statement and listed as the new person's
     * newest claim. False when not moved.
     */
    public boolean reassignClaim(String sheetId, long claimId, long fromId, long toId, Set<ClaimStatus> allowed) {
        List<String> from = allowed.stream().map(Enum::name).toList();
        String in = String.join(", ", java.util.Collections.nCopies(from.size(), "?"));
        List<Object> args = new ArrayList<>(List.of(toId, sheetId, claimId, sheetId, fromId));
        args.addAll(from);
        return jdbc.update("UPDATE claim SET person_id = ?, stated = FALSE, stated_due = NULL, stated_whole = FALSE,"
                + " listed = (" + NEXT_LISTED + ")"
                + " WHERE id = ? AND sheet_id = ? AND person_id = ? AND status IN (" + in + ")", args.toArray()) == 1;
    }

    /** Unbind a claim of the sheet from any statement and list it as its person's newest claim (a move to its own
     *  person). */
    public void unbindClaim(String sheetId, long claimId) {
        jdbc.update("UPDATE claim SET stated = FALSE, stated_due = NULL, stated_whole = FALSE, listed = (" + NEXT_LISTED
                + ") WHERE id = ? AND sheet_id = ?", sheetId, claimId, sheetId);
    }

    /** The number of the claim a claim of the sheet corrects, or null when it is no correction. */
    public String claimCorrects(String sheetId, long claimId) {
        List<String> c = jdbc.queryForList("SELECT corrects FROM claim WHERE id = ? AND sheet_id = ?", String.class,
                claimId, sheetId);
        return c.isEmpty() ? null : c.get(0);
    }

    /** Refuse a correction unless the person of the sheet has a SETTLED claim with the number it corrects. */
    public void checkCorrects(String sheetId, long personId, String corrects) throws InvalidClaimException {
        if (corrects == null) {
            return;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? AND number = ?"
                + " AND status = 'SETTLED'", Integer.class, sheetId, personId, corrects);
        if (n == null || n == 0) {
            throw new InvalidClaimException("A correction must name the number of a SETTLED claim of this person");
        }
    }

    /** Refuses a correction larger than what remains of the claim it corrects: the target's amount less the
     *  amounts of the corrections already made against it (VOID or DELETED ones, and the claim being edited, left out). */
    public void checkCorrectionLimit(String sheetId, long personId, String corrects, BigDecimal amount, Long excludeClaimId)
            throws InvalidClaimException {
        if (corrects == null || amount == null) {
            return;
        }
        List<BigDecimal> target = jdbc.queryForList("SELECT amount FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND number = ? AND status = 'SETTLED'", BigDecimal.class, sheetId, personId, corrects);
        if (target.isEmpty()) {
            return;
        }
        BigDecimal made = jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM claim WHERE sheet_id = ?"
                + " AND corrects = ? AND status NOT IN ('VOID', 'DELETED') AND id <> ?", BigDecimal.class,
                sheetId, corrects, excludeClaimId == null ? -1L : excludeClaimId);
        BigDecimal remaining = target.get(0).add(made == null ? BigDecimal.ZERO : made).setScale(2, RoundingMode.HALF_UP);
        if (amount.negate().compareTo(remaining) > 0) {
            throw new InvalidClaimException("A correction may not exceed what remains of claim " + corrects + " ("
                    + remaining.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP) + ")");
        }
    }

    /** The status of a claim of the sheet, or null when the sheet has no such claim. */
    public ClaimStatus claimStatus(String sheetId, long claimId) {
        List<String> s = jdbc.queryForList("SELECT status FROM claim WHERE id = ? AND sheet_id = ?", String.class,
                claimId, sheetId);
        return s.isEmpty() ? null : ClaimStatus.valueOf(s.get(0));
    }

    /** A claim of the sheet as stored, with its person's name. */
    public StoredClaim claim(String sheetId, long claimId) {
        return jdbc.queryForObject(
                "SELECT p.name, c.amount, c.claim_date, c.status, c.number, c.opened_by, c.due_by FROM claim c JOIN person p ON p.id = c.person_id"
                        + " WHERE c.id = ? AND c.sheet_id = ?",
                (rs, n) -> new StoredClaim(rs.getString("name"), rs.getBigDecimal("amount").setScale(2),
                        rs.getDate("claim_date").toLocalDate(), ClaimStatus.valueOf(rs.getString("status")),
                        rs.getString("number"), rs.getString("opened_by"), storedDueBy(sheetId, rs)),
                claimId, sheetId);
    }

    /** A claim row's stored due-by, else (a claim from before due-bys were kept) its date plus the sheet's terms. */
    private LocalDate storedDueBy(String sheetId, java.sql.ResultSet rs) throws java.sql.SQLException {
        Date stored = rs.getDate("due_by");
        if (stored != null) {
            return stored.toLocalDate();
        }
        LocalDate date = rs.getDate("claim_date").toLocalDate();
        return date.plusDays(settings(sheetId).terms(date));
    }

    /** The due-by a claim dated {@code date} of a person of the grade with no terms of their own would be fixed
     *  with if created now: the business day that many after its date of the grade's terms in force on the sheet's
     *  today, else the sheet's. */
    public LocalDate dueByForGrade(String sheetId, String grade, LocalDate date) {
        return businessDaysAfter(date, settings(sheetId).termsFor(grade, today(sheetId)), holidaySet(sheetId));
    }

    /** The sheet's holidays as a set. */
    private java.util.Set<LocalDate> holidaySet(String sheetId) {
        return new java.util.HashSet<>(holidays(sheetId));
    }

    /**
     * The {@code terms}-th business day after {@code date}: counting forward from the day after it, skipping every
     * Saturday, Sunday and holiday. With terms 0 the date itself.
     */
    public static LocalDate businessDaysAfter(LocalDate date, int terms, java.util.Set<LocalDate> holidays) {
        LocalDate d = date;
        int left = terms;
        while (left > 0) {
            d = d.plusDays(1);
            if (isBusinessDay(d, holidays)) {
                left--;
            }
        }
        return d;
    }

    /** Whether the date is neither a Saturday, a Sunday nor one of the holidays. */
    public static boolean isBusinessDay(LocalDate d, java.util.Set<LocalDate> holidays) {
        java.time.DayOfWeek w = d.getDayOfWeek();
        return w != java.time.DayOfWeek.SATURDAY && w != java.time.DayOfWeek.SUNDAY && !holidays.contains(d);
    }

    /** The due-by a claim of a person of the sheet dated {@code date} would be fixed with if added now: the business
     *  day that many after its date of the terms in force on the sheet's today (the day it is created). */
    public LocalDate dueByFor(String sheetId, long personId, LocalDate date) {
        return businessDaysAfter(date, termsFor(sheetId, personId, date), holidaySet(sheetId));
    }

    /** The terms a claim of a person of the sheet would be fixed with if added now, each looked up on the sheet's
     *  today (the day it is created), not the claim's date: the person's own terms, else the terms of the grade they
     *  have that day, else the sheet's. */
    private int termsFor(String sheetId, long personId, LocalDate date) {
        LocalDate created = today(sheetId);
        Integer own = personTermsOn(sheetId, personId, created);
        return own != null ? own : settings(sheetId).termsFor(grades(sheetId).on(personId, created), created);
    }

    /**
     * After {@code holiday} is added to the sheet: works out again the due-by of every claim of the sheet that is not
     * SETTLED or VOID and is due on or after the holiday, from its date with the terms it was fixed with, over the
     * holidays now on the sheet. A claim from before its terms were kept takes the business days from its date to its
     * due-by over the holidays as they were before this one. A due-by a steward set directly stays as set.
     */
    public void refixDueBys(String sheetId, LocalDate holiday) {
        java.util.Set<LocalDate> now = holidaySet(sheetId);
        java.util.Set<LocalDate> before = new java.util.HashSet<>(now);
        before.remove(holiday);
        record Due(long id, LocalDate date, LocalDate dueBy, Integer terms) {
        }
        List<Due> dues = jdbc.query("SELECT id, claim_date, due_by, due_terms FROM claim WHERE sheet_id = ?"
                + " AND status NOT IN ('SETTLED', 'VOID') AND due_by IS NOT NULL AND NOT due_by_set AND due_by >= ?",
                (rs, n) -> new Due(rs.getLong("id"), rs.getDate("claim_date").toLocalDate(),
                        rs.getDate("due_by").toLocalDate(), rs.getObject("due_terms", Integer.class)),
                sheetId, Date.valueOf(holiday));
        for (Due d : dues) {
            int terms = d.terms() != null ? d.terms() : businessDaysBetween(d.date(), d.dueBy(), before);
            LocalDate dueBy = businessDaysAfter(d.date(), terms, now);
            jdbc.update("UPDATE claim SET due_by = ?, due_terms = ? WHERE id = ? AND sheet_id = ?",
                    Date.valueOf(dueBy), terms, d.id(), sheetId);
        }
    }

    /** The number of business days after {@code from} up to and including {@code to}. */
    private static int businessDaysBetween(LocalDate from, LocalDate to, java.util.Set<LocalDate> holidays) {
        int n = 0;
        for (LocalDate d = from.plusDays(1); !d.isAfter(to); d = d.plusDays(1)) {
            if (isBusinessDay(d, holidays)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Move a claim of the sheet to a status, only when its current status allows it (checked in the same
     * update, so two users racing cannot both move it); false when not moved.
     */
    public boolean moveClaim(String sheetId, long claimId, ClaimStatus status) {
        return moveClaim(sheetId, claimId, status, status.allowedFrom());
    }

    /** Move a claim of the sheet to a status, only when it is now in one of {@code allowed}; false when not moved. */
    public boolean moveClaim(String sheetId, long claimId, ClaimStatus status, Set<ClaimStatus> allowed) {
        List<String> from = allowed.stream().map(Enum::name).toList();
        if (from.isEmpty()) {
            return false;
        }
        String in = String.join(", ", java.util.Collections.nCopies(from.size(), "?"));
        List<Object> args = new ArrayList<>(List.of(status.name(), claimId, sheetId));
        args.addAll(from);
        return jdbc.update("UPDATE claim SET status = ? WHERE id = ? AND sheet_id = ? AND status IN (" + in + ")",
                args.toArray()) == 1;
    }

    /** The date period numbering starts from, or null when it is off. */
    public LocalDate periodNumberingFrom(String sheetId) {
        List<Date> d = jdbc.queryForList("SELECT period_numbering_from FROM sheet WHERE id = ?", Date.class, sheetId);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    public void setPeriodNumberingFrom(String sheetId, LocalDate date) {
        jdbc.update("UPDATE sheet SET period_numbering_from = ? WHERE id = ?", date == null ? null : Date.valueOf(date),
                sheetId);
    }

    /**
     * Give a just-settled (or approved) claim of the sheet its number. While period numbering is on (its date set and the sheet's
     * today on or after it) that is the next number in the claim's period, {@code <period>-<n>}, or {@code X-<n>} in
     * its own sequence for a claim in no period; otherwise the tree's next number in the fiscal year of the claim's
     * due-by, {@code FY<yyyy>-<n>}. A counter is taken and bumped in
     * one statement (and its row stays locked until the transaction ends), so two claims opened at once get
     * different numbers, with no gaps.
     */
    public String numberClaim(String sheetId, long claimId) {
        LocalDate from = periodNumberingFrom(sheetId);
        LocalDate today = today(sheetId);
        String number;
        if (from != null && today != null && !today.isBefore(from)) {
            LocalDate dueBy = claim(sheetId, claimId).dueBy();
            String period = periods(sheetId).stream().filter(p -> p.contains(dueBy)).map(StoredPeriod::name)
                    .findFirst().orElse(null);
            String key = period == null ? "" : period.toLowerCase();
            List<Integer> bumped = jdbc.queryForList("SELECT last_number FROM FINAL TABLE (UPDATE claim_number_seq"
                    + " SET last_number = last_number + 1 WHERE sheet_id = ? AND seq_key = ?)", Integer.class,
                    sheetId, key);
            int n;
            if (bumped.isEmpty()) {
                jdbc.update("INSERT INTO claim_number_seq (sheet_id, seq_key, last_number) VALUES (?, ?, 1)",
                        sheetId, key);
                n = 1;
            } else {
                n = bumped.get(0);
            }
            number = (period == null ? "X" : period) + "-" + n;
        } else {
            // the tree's one sheet-wide sequence, restarting each fiscal year: the next after the last number given
            // in the claim's fiscal year (of its due-by) on any sheet of the tree
            StoredClaim claim = claim(sheetId, claimId);
            LocalDate placed = claim.dueBy() != null ? claim.dueBy() : claim.date();
            String fy = FiscalYear.nameOf(placed, fiscalStartMonth(sheetId));
            List<String> tree = wholeTree(sheetId);
            String in = String.join(", ", java.util.Collections.nCopies(tree.size(), "?"));
            // lock the tree's sheets so two claims opened at once get different numbers
            jdbc.queryForList("SELECT id FROM sheet WHERE id IN (" + in + ") ORDER BY id FOR UPDATE", String.class,
                    tree.toArray());
            List<Object> args = new ArrayList<>(tree);
            args.add(fy);
            Integer last = jdbc.queryForObject("SELECT COALESCE(MAX(last_number), 0) FROM claim_fy_seq WHERE sheet_id IN ("
                    + in + ") AND fy = ?", Integer.class, args.toArray());
            int n = (last == null ? 0 : last) + 1;
            if (jdbc.update("UPDATE claim_fy_seq SET last_number = ? WHERE sheet_id = ? AND fy = ?", n, sheetId,
                    fy) == 0) {
                jdbc.update("INSERT INTO claim_fy_seq (sheet_id, fy, last_number) VALUES (?, ?, ?)", sheetId, fy, n);
            }
            number = fy + "-" + n;
        }
        jdbc.update("UPDATE claim SET number = ? WHERE id = ? AND sheet_id = ?", number, claimId, sheetId);
        return number;
    }

    /** Every sheet of the sheet's tree, itself included: its topmost ancestor and all that one's descendants. */
    public List<String> wholeTree(String sheetId) {
        List<String> up = ancestors(sheetId);
        String root = up.isEmpty() ? sheetId : up.get(up.size() - 1);
        List<String> tree = new ArrayList<>();
        tree.add(root);
        tree.addAll(descendants(root));
        if (!tree.contains(sheetId)) {
            tree.add(sheetId);
        }
        return tree;
    }

    /** Whether period numbering is on: its date set and the sheet's today on or after it. */
    public boolean periodNumberingOn(String sheetId) {
        LocalDate from = periodNumberingFrom(sheetId);
        LocalDate today = today(sheetId);
        return from != null && today != null && !today.isBefore(from);
    }

    /** The name of the sheet's period whose dates contain a date, or null when none does. */
    public String periodOf(String sheetId, LocalDate date) {
        return periods(sheetId).stream().filter(p -> p.contains(date)).map(StoredPeriod::name).findFirst()
                .orElse(null);
    }

    /** Change the date of a claim of the sheet, only while it is in one of {@code allowed} (checked in the same
     *  update); its due-by and any statement binding are kept. False when not changed. */
    public boolean redateClaim(String sheetId, long claimId, LocalDate date, Set<ClaimStatus> allowed) {
        List<String> from = allowed.stream().map(Enum::name).toList();
        String in = String.join(", ", java.util.Collections.nCopies(from.size(), "?"));
        List<Object> args = new ArrayList<>(List.of(Date.valueOf(date), claimId, sheetId));
        args.addAll(from);
        return jdbc.update("UPDATE claim SET claim_date = ? WHERE id = ? AND sheet_id = ? AND status IN (" + in + ")",
                args.toArray()) == 1;
    }

    /** Set the due-by of a claim of the sheet directly, if it is in one of the statuses; it then stays as set when a
     *  holiday is added. Whether it was set. */
    public boolean setClaimDueBy(String sheetId, long claimId, LocalDate dueBy, Set<ClaimStatus> allowed) {
        List<String> from = allowed.stream().map(Enum::name).toList();
        String in = String.join(", ", java.util.Collections.nCopies(from.size(), "?"));
        List<Object> args = new ArrayList<>(List.of(Date.valueOf(dueBy), claimId, sheetId));
        args.addAll(from);
        return jdbc.update("UPDATE claim SET due_by = ?, due_by_set = TRUE WHERE id = ? AND sheet_id = ? AND status IN ("
                + in + ")", args.toArray()) == 1;
    }

    /** Keep the reason a steward gave for rejecting a claim of the sheet. */
    public void setRejectReason(String sheetId, long claimId, String reason) {
        jdbc.update("UPDATE claim SET reject_reason = ? WHERE id = ? AND sheet_id = ?", reason, claimId, sheetId);
    }

    /** The user holding the lock on a claim of the sheet, or null when it is not locked. */
    public String claimLockedBy(String sheetId, long claimId) {
        List<String> by = jdbc.queryForList("SELECT locked_by FROM claim WHERE id = ? AND sheet_id = ?", String.class,
                claimId, sheetId);
        return by.isEmpty() ? null : by.get(0);
    }

    /** Lock a claim of the sheet for a user, releasing any other lock the user holds on a claim of the same person. */
    public void lockClaim(String sheetId, long claimId, String user) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND LOWER(locked_by) = LOWER(?) AND id <> ?"
                + " AND person_id = (SELECT person_id FROM claim WHERE id = ? AND sheet_id = ?)",
                sheetId, user, claimId, claimId, sheetId);
        jdbc.update("UPDATE claim SET locked_by = ? WHERE id = ? AND sheet_id = ?", user, claimId, sheetId);
    }

    /** Release a user's lock (name case ignored) on a claim of the sheet; a lock held by another user is left alone. */
    public void unlockClaim(String sheetId, long claimId, String user) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE id = ? AND sheet_id = ? AND LOWER(locked_by) = LOWER(?)", claimId,
                sheetId, user);
    }

    /** Release every claim lock of the sheet. */
    public void unlockClaims(String sheetId) {
        jdbc.update("UPDATE claim SET locked_by = NULL WHERE sheet_id = ? AND locked_by IS NOT NULL", sheetId);
    }

    /** Record the user who opened a just-opened claim of the sheet. */
    public void setOpenedBy(String sheetId, long claimId, String user) {
        jdbc.update("UPDATE claim SET opened_by = ? WHERE id = ? AND sheet_id = ?", user, claimId, sheetId);
    }

    /** Record the user who last edited a claim of the sheet. */
    public void setEditedBy(String sheetId, long claimId, String user) {
        jdbc.update("UPDATE claim SET edited_by = ? WHERE id = ? AND sheet_id = ?", user, claimId, sheetId);
    }

    /** The user who last edited a claim of the sheet, null when it was never edited. */
    public String claimEditedBy(String sheetId, long claimId) {
        List<String> s = jdbc.queryForList("SELECT edited_by FROM claim WHERE id = ? AND sheet_id = ?", String.class,
                claimId, sheetId);
        return s.isEmpty() ? null : s.get(0);
    }

    /** Change a DRAFT claim of the sheet; false when the sheet has no such DRAFT claim. */
    public boolean updateClaim(String sheetId, long claimId, BigDecimal amount, LocalDate date, String note,
            String corrects, String ref) {
        return jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ?, corrects = ?, ref = ? WHERE id = ?"
                + " AND sheet_id = ? AND status = 'DRAFT'",
                amount, Date.valueOf(date), note, corrects, ref, claimId, sheetId) == 1;
    }

    /** How names (and aliases) are sorted: ignoring case, then by case. */
    static final java.util.Comparator<String> NAME_ORDER =
            String.CASE_INSENSITIVE_ORDER.thenComparing(java.util.Comparator.naturalOrder());

    /** Whether another person of the sheet (not {@code exceptId}) already has this name, or anyone has it as an
     *  alias, ignoring case. */
    public boolean nameInUse(String sheetId, String name, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?) AND (? IS NULL OR id <> ?)",
                Integer.class, sheetId, name, exceptId, exceptId);
        return (n != null && n > 0) || aliasInUse(sheetId, name);
    }

    /** The sheets of the sheet's tree that exist: its ancestors, then its descendants (never the sheet itself). */
    public List<String> treeSheets(String sheetId) {
        List<String> tree = new ArrayList<>();
        for (String s : ancestors(sheetId)) {
            if (!tree.contains(s) && !s.equals(sheetId) && today(s) != null) {
                tree.add(s);
            }
        }
        for (String s : descendants(sheetId)) {
            if (!tree.contains(s) && !s.equals(sheetId) && today(s) != null) {
                tree.add(s);
            }
        }
        return tree;
    }

    /** The case-folded names and aliases used on the other sheets of the sheet's tree, skipping one person (null:
     *  none skipped). */
    public Set<String> treeNameKeys(String sheetId, Long exceptPersonId) {
        Set<String> keys = new HashSet<>();
        for (String s : treeSheets(sheetId)) {
            keys.addAll(jdbc.queryForList("SELECT name_key FROM person WHERE sheet_id = ? AND (? IS NULL OR id <> ?)",
                    String.class, s, exceptPersonId, exceptPersonId));
            keys.addAll(jdbc.queryForList("SELECT alias_key FROM person_alias WHERE sheet_id = ?"
                    + " AND (? IS NULL OR person_id <> ?)", String.class, s, exceptPersonId, exceptPersonId));
        }
        return keys;
    }

    /** Whether another sheet of the sheet's tree already uses this as a name or alias, ignoring case. */
    public boolean nameInTree(String sheetId, String name, Long exceptPersonId) {
        return treeNameKeys(sheetId, exceptPersonId).contains(name.toLowerCase(java.util.Locale.ROOT));
    }

    /** Whether a name or any of the aliases is among the tree's case-folded names and aliases. */
    static boolean clashes(Set<String> treeKeys, String name, List<String> aliases) {
        if (treeKeys.contains(name.toLowerCase(java.util.Locale.ROOT))) {
            return true;
        }
        for (String a : aliases) {
            if (treeKeys.contains(a.toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** Whether a person of the sheet clashes: their name or an alias of theirs is used on another sheet of its tree. */
    public boolean personClashes(String sheetId, long personId) {
        return clashes(treeNameKeys(sheetId, null), personName(sheetId, personId), personAliases(sheetId, personId));
    }

    /** Whether anyone on the sheet has this alias, ignoring case. */
    public boolean aliasInUse(String sheetId, String alias) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = LOWER(?)",
                Integer.class, sheetId, alias);
        return n != null && n > 0;
    }

    /** Give a person of the sheet an alias. */
    public void addAlias(String sheetId, long personId, String alias) {
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias) VALUES (?, ?, ?)", sheetId, personId, alias);
    }

    /** The id of the person of the sheet with this name, or else this alias, ignoring case; null when none has it. */
    /** The ids and statuses of a person's claims of the sheet on a date with a note (blank and none alike), not VOID
     *  or DELETED, newest first. */
    public List<Map.Entry<Long, ClaimStatus>> matchingClaims(String sheetId, long personId, LocalDate date, String note) {
        return jdbc.query("SELECT id, status FROM claim WHERE sheet_id = ? AND person_id = ? AND claim_date = ?"
                + " AND COALESCE(note, '') = ? AND status NOT IN ('VOID', 'DELETED') ORDER BY id DESC",
                (rs, i) -> Map.entry(rs.getLong("id"), ClaimStatus.valueOf(rs.getString("status"))), sheetId, personId,
                Date.valueOf(date), note == null ? "" : note);
    }

    /** Sets the amount of a DRAFT claim of the sheet; false when there is no such DRAFT. */
    public boolean setDraftAmount(String sheetId, long claimId, BigDecimal amount) {
        return jdbc.update("UPDATE claim SET amount = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'", amount,
                claimId, sheetId) > 0;
    }

    public Long personIdByName(String sheetId, String name) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND name_key = LOWER(?)",
                Long.class, sheetId, name);
        if (ids.isEmpty()) {
            ids = jdbc.queryForList("SELECT person_id FROM person_alias WHERE sheet_id = ? AND alias_key = LOWER(?)",
                    Long.class, sheetId, name);
        }
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** Add a person with their own terms (null: none). */
    public void addPerson(String sheetId, String name, String grade, Integer terms) {
        addPerson(sheetId, name, grade, terms, null);
    }

    /** Add a person with their own terms (null: none) and contact (null: none). */
    public void addPerson(String sheetId, String name, String grade, Integer terms, String contact) {
        jdbc.update("INSERT INTO person (sheet_id, name, grade, terms, contact, added_on) VALUES (?, ?, ?, ?, ?,"
                + " (SELECT today FROM sheet WHERE id = ?))", sheetId, name, grade, terms, contact, sheetId);
    }

    /** Whether a person of the sheet other than {@code exceptId} (null: none excepted) has this contact. */
    public boolean contactInUse(String sheetId, String contact, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ? AND (? IS NULL OR id <> ?)",
                Integer.class, sheetId, contact, exceptId, exceptId);
        return n != null && n > 0;
    }

    /** A person's contact, null when they have none. */
    /** The sheets the people of the sheet named {@code name} (compared as names are compared) were transferred from;
     *  empty when there is no such person or they were never transferred. */
    public List<String> originsOf(String sheetId, String name) {
        return jdbc.queryForList("SELECT origin_sheet FROM person WHERE sheet_id = ? AND origin_sheet IS NOT NULL"
                + " AND LOWER(TRIM(name)) = ?", String.class, sheetId, name.trim().toLowerCase(java.util.Locale.ROOT));
    }

    public String personContact(String sheetId, long personId) {
        List<String> c = jdbc.query("SELECT contact FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getString("contact"), personId, sheetId);
        return c.isEmpty() ? null : c.get(0);
    }

    /**
     * A person's own terms in force on a date: those of their latest dated terms on or before it, else those recorded
     * from the beginning of time; null when they have none then.
     */
    public Integer personTermsOn(String sheetId, long personId, LocalDate date) {
        List<Integer[]> dated = jdbc.query("SELECT terms FROM person_terms WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date <= ? ORDER BY from_date DESC LIMIT 1",
                (rs, n) -> new Integer[] { (Integer) rs.getObject("terms", Integer.class) }, sheetId, personId,
                Date.valueOf(date));
        return dated.isEmpty() ? personTerms(sheetId, personId) : dated.get(0)[0];
    }

    /** The dated terms of the people of the sheet: by person, by from-date, the terms (null: none). */
    public Map<Long, java.util.TreeMap<LocalDate, Integer>> datedPersonTerms(String sheetId) {
        Map<Long, java.util.TreeMap<LocalDate, Integer>> all = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, terms FROM person_terms WHERE sheet_id = ?", rs -> {
            all.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.TreeMap<>())
                    .put(rs.getDate("from_date").toLocalDate(), (Integer) rs.getObject("terms", Integer.class));
        }, sheetId);
        return all;
    }

    /** Record a person's own terms (null: none) from a date, replacing those already recorded from that date. */
    public void setPersonTerms(String sheetId, long personId, Integer terms, LocalDate from) {
        Date fromDate = Date.valueOf(from);
        int updated = jdbc.update("UPDATE person_terms SET terms = ? WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date = ?", terms, sheetId, personId, fromDate);
        if (updated == 0) {
            jdbc.update("INSERT INTO person_terms (sheet_id, person_id, from_date, terms) VALUES (?, ?, ?, ?)",
                    sheetId, personId, fromDate, terms);
        }
    }

    /** Whether a person has terms recorded from a date, and if so (as a one-element array) what they are. */
    public Integer[] personTermsFrom(String sheetId, long personId, LocalDate from) {
        List<Integer[]> t = jdbc.query("SELECT terms FROM person_terms WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date = ?", (rs, n) -> new Integer[] { (Integer) rs.getObject("terms", Integer.class) },
                sheetId, personId, Date.valueOf(from));
        return t.isEmpty() ? null : t.get(0);
    }

    /** A person's own terms recorded from the beginning of time, null when they have none. */
    public Integer personTerms(String sheetId, long personId) {
        List<Integer> t = jdbc.query("SELECT terms FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> (Integer) rs.getObject("terms", Integer.class), personId, sheetId);
        return t.isEmpty() ? null : t.get(0);
    }

    /**
     * Change a person of the sheet and bump their version, only while they are still at {@code version} (null:
     * any) — checked in the same update, so two editors racing cannot both save; false when not changed.
     */
    public boolean updatePerson(String sheetId, long personId, String name, Integer terms, String contact,
            Integer version) {
        return jdbc.update("UPDATE person SET name = ?, terms = ?, contact = ?, version = version + 1"
                + " WHERE id = ? AND sheet_id = ? AND (CAST(? AS INT) IS NULL OR version = ?)",
                name, terms, contact, personId, sheetId, version, version) == 1;
    }

    /** Move a person's version on, as a save of the person form does, leaving its values as they are. */
    public void touchPerson(String sheetId, long personId) {
        jdbc.update("UPDATE person SET version = version + 1 WHERE id = ? AND sheet_id = ?", personId, sheetId);
    }

    /** The grades of the people of the sheet: each one's first grade from the beginning, then every dated one. */
    public Grades grades(String sheetId) {
        Grades grades = new Grades();
        jdbc.query("SELECT id, grade FROM person WHERE sheet_id = ?",
                rs -> {
                    grades.put(rs.getLong("id"), null, rs.getString("grade"));
                }, sheetId);
        jdbc.query("SELECT person_id, from_date, grade FROM person_grade WHERE sheet_id = ?",
                rs -> {
                    grades.put(rs.getLong("person_id"), rs.getDate("from_date").toLocalDate(), rs.getString("grade"));
                }, sheetId);
        return grades;
    }

    /** Record a person's grade from a date, replacing the one already recorded from that date. */
    public void setGrade(String sheetId, long personId, String grade, LocalDate from) {
        Date fromDate = Date.valueOf(from);
        Date madeOn = Date.valueOf(today(sheetId));
        int updated = jdbc.update("UPDATE person_grade SET grade = ?, made_on = ? WHERE sheet_id = ? AND person_id = ?"
                + " AND from_date = ?", grade, madeOn, sheetId, personId, fromDate);
        if (updated == 0) {
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, from_date, grade, made_on) VALUES (?, ?, ?, ?, ?)",
                    sheetId, personId, fromDate, grade, madeOn);
        }
    }

    /** Turn every grade record of a person on one grade (their first grade and every dated one) into another. */
    public void regrade(String sheetId, long personId, String from, String into) {
        jdbc.update("UPDATE person SET grade = ? WHERE id = ? AND sheet_id = ? AND grade = ?", into, personId, sheetId, from);
        jdbc.update("UPDATE person_grade SET grade = ? WHERE sheet_id = ? AND person_id = ? AND grade = ?", into, sheetId,
                personId, from);
    }

    /** Retire a person of the sheet from a date. */
    public void retirePerson(String sheetId, long personId, LocalDate from) {
        jdbc.update("UPDATE person SET retired_from = ?, retired_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE id = ? AND sheet_id = ?", Date.valueOf(from), sheetId, personId, sheetId);
    }

    /** Unretire a person of the sheet on a date: their retirement is kept as a past one, from its date to that day. */
    public void unretirePerson(String sheetId, long personId, LocalDate on) {
        jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date, retired_on)"
                + " SELECT sheet_id, id, retired_from, ?, retired_on FROM person WHERE id = ? AND sheet_id = ?"
                + " AND retired_from IS NOT NULL", Date.valueOf(on), personId, sheetId);
        jdbc.update("UPDATE person SET retired_from = NULL, retired_on = NULL WHERE id = ? AND sheet_id = ?",
                personId, sheetId);
    }

    /** The snapshot lines of each person of the sheet, as "day due-total" lines, oldest first. */
    private Map<Long, List<String>> snapshotLines(String sheetId) {
        Map<Long, List<String>> lines = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, snapshot_day, due_total FROM person_snapshot WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    lines.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(rs.getDate("snapshot_day").toLocalDate() + " " + rs.getString("due_total"));
                }, sheetId);
        return lines;
    }

    /** The standing statements of each person of the sheet, as "statement-date due-total" lines, in the order
     *  taken (an as-of statement falls where it was taken, not by its date). */
    private Map<Long, List<String>> statementLines(String sheetId) {
        Map<Long, List<String>> lines = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, statement_date, due_total FROM person_statement WHERE sheet_id = ?"
                + " ORDER BY person_id, seq",
                rs -> {
                    Date date = rs.getDate("statement_date");
                    String total = rs.getString("due_total");
                    lines.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add((date == null ? "" : date.toLocalDate().toString()) + " " + (total == null ? "" : total));
                }, sheetId);
        return lines;
    }

    /** Keep one snapshot line per person of {@code sheet}: the day being left and their due-total on it. */
    public void addSnapshots(String sheetId, LocalDate day, Sheet sheet) {
        for (Person p : sheet.people()) {
            jdbc.update("INSERT INTO person_snapshot (sheet_id, person_id, snapshot_day, due_total) VALUES (?, ?, ?, ?)",
                    sheetId, p.id(), Date.valueOf(day), p.dueTotal());
        }
    }

    /** The past retirements of each person of the sheet, as "from to to" lines, oldest first. */
    private Map<Long, List<String>> pastRetirements(String sheetId) {
        Map<Long, List<String>> lines = new LinkedHashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    lines.computeIfAbsent(rs.getLong("person_id"), k -> new ArrayList<>())
                            .add(rs.getDate("from_date").toLocalDate() + " to " + rs.getDate("to_date").toLocalDate());
                }, sheetId);
        return lines;
    }

    /** The date a person of the sheet is retired from, or null when they are not retired. */
    public LocalDate retiredFrom(String sheetId, long personId) {
        List<Date> d = jdbc.queryForList("SELECT retired_from FROM person WHERE id = ? AND sheet_id = ?", Date.class,
                personId, sheetId);
        return d.isEmpty() || d.get(0) == null ? null : d.get(0).toLocalDate();
    }

    /** Refuse a claim dated after the retirement date of its person. */
    public void checkNotRetired(String sheetId, long personId, LocalDate date) throws InvalidClaimException {
        LocalDate from = retiredFrom(sheetId, personId);
        if (from != null && date.isAfter(from)) {
            throw new InvalidClaimException("This person is retired from " + from
                    + "; a claim cannot be dated after that");
        }
        List<Map<String, Object>> past = jdbc.queryForList("SELECT from_date, to_date FROM person_retirement"
                + " WHERE sheet_id = ? AND person_id = ? AND from_date < ? AND to_date > ? ORDER BY id", sheetId,
                personId, Date.valueOf(date), Date.valueOf(date));
        if (!past.isEmpty()) {
            Map<String, Object> r = past.get(0);
            throw new InvalidClaimException("This person was retired from " + r.get("FROM_DATE") + " to "
                    + r.get("TO_DATE") + "; a claim cannot be dated between");
        }
    }

    /** The id of the person a claim of the sheet belongs to, or null when the sheet has no such claim. */
    public Long claimPersonId(String sheetId, long claimId) {
        List<Long> ids = jdbc.queryForList("SELECT person_id FROM claim WHERE id = ? AND sheet_id = ?", Long.class,
                claimId, sheetId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** The note of a claim of the sheet. */
    public String claimNote(String sheetId, long claimId) {
        return jdbc.queryForObject("SELECT note FROM claim WHERE id = ? AND sheet_id = ?", String.class, claimId,
                sheetId);
    }

    /** Leave an OPEN claim of the sheet with the rest of its amount after a split, unbound from any statement (checked
     *  OPEN in the same update); false when it is not OPEN. */
    public boolean splitClaim(String sheetId, long claimId, BigDecimal rest) {
        return jdbc.update("UPDATE claim SET amount = ?, stated = FALSE, stated_due = NULL, stated_whole = FALSE"
                + " WHERE id = ? AND sheet_id = ? AND status = 'OPEN'", rest, claimId, sheetId) == 1;
    }

    /** Record the number of the claim a claim of the sheet was split from. */
    public void setSplitFrom(String sheetId, long claimId, String number) {
        jdbc.update("UPDATE claim SET split_from = ? WHERE id = ? AND sheet_id = ?", number, claimId, sheetId);
    }

    /** Lock a person of the sheet's row until the transaction ends. */
    /** The ids of the sheet's people in list order (by position, new people at the end). */
    public List<Long> personOrder(String sheetId) {
        return jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY COALESCE(list_position, id), id",
                Long.class, sheetId);
    }

    /** Swap the list positions of two people of the sheet. */
    public void swapPositions(String sheetId, long a, long b) {
        Long pa = jdbc.queryForObject("SELECT COALESCE(list_position, id) FROM person WHERE id = ? AND sheet_id = ?",
                Long.class, a, sheetId);
        Long pb = jdbc.queryForObject("SELECT COALESCE(list_position, id) FROM person WHERE id = ? AND sheet_id = ?",
                Long.class, b, sheetId);
        jdbc.update("UPDATE person SET list_position = ? WHERE id = ? AND sheet_id = ?", pb, a, sheetId);
        jdbc.update("UPDATE person SET list_position = ? WHERE id = ? AND sheet_id = ?", pa, b, sheetId);
    }

    public void lockPerson(String sheetId, long personId) {
        jdbc.queryForList("SELECT id FROM person WHERE id = ? AND sheet_id = ? FOR UPDATE", Long.class, personId, sheetId);
    }

    /** Bind a claim of the sheet to a due as shown, late charge included (null: n/a) when {@code stated}, else leave
     *  it unbound (live). */
    public void bindClaim(String sheetId, long claimId, boolean stated, BigDecimal due) {
        jdbc.update("UPDATE claim SET stated = ?, stated_due = ?, stated_whole = ? WHERE id = ? AND sheet_id = ?",
                stated, stated ? due : null, stated, claimId, sheetId);
    }

    /** The due a claim of the sheet is bound to by a statement, or null when it is unbound (or bound to n/a). */
    public BigDecimal statedDue(String sheetId, long claimId) {
        List<BigDecimal> due = jdbc.queryForList("SELECT stated_due FROM claim WHERE id = ? AND sheet_id = ? AND stated",
                BigDecimal.class, claimId, sheetId);
        return due.isEmpty() || due.get(0) == null ? null : due.get(0).setScale(2);
    }

    /** Count a statement taken of a person of the sheet, with its due-total and date. */
    public void recordStatement(String sheetId, long personId, String dueTotal, LocalDate date) {
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, statement_total = ?, statement_date = ?"
                + " WHERE id = ? AND sheet_id = ?", dueTotal, Date.valueOf(date), personId, sheetId);
        jdbc.update("INSERT INTO person_statement (sheet_id, person_id, seq, due_total, statement_date, taken_on)"
                + " SELECT p.sheet_id, p.id, p.statement_count, p.statement_total, p.statement_date, s.today"
                + " FROM person p JOIN sheet s ON s.id = p.sheet_id WHERE p.id = ? AND p.sheet_id = ?", personId, sheetId);
    }

    /** How many statements have been taken of a person of the sheet (0 with none, or no such person). */
    public int statementCount(String sheetId, long personId) {
        List<Integer> n = jdbc.queryForList("SELECT statement_count FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, personId, sheetId);
        return n.isEmpty() ? 0 : n.get(0);
    }

    /** The due-total of a person's last statement (as shown), or null with none. */
    public String statementTotal(String sheetId, long personId) {
        List<String> t = jdbc.queryForList("SELECT statement_total FROM person WHERE id = ? AND sheet_id = ?",
                String.class, personId, sheetId);
        return t.isEmpty() ? null : t.get(0);
    }

    /**
     * Cancel a person's last statement: every claim of theirs it bound is unbound (live again; a figure bound by an
     * earlier statement is not restored), the count goes down by one and the person shows the statement before it
     * (or none).
     */
    public void cancelStatement(String sheetId, long personId) {
        jdbc.update("UPDATE claim SET stated = FALSE, stated_due = NULL, stated_whole = FALSE WHERE person_id = ? AND sheet_id = ?",
                personId, sheetId);
        jdbc.update("DELETE FROM person_statement WHERE person_id = ? AND sheet_id = ?"
                + " AND seq >= (SELECT statement_count FROM person WHERE id = ? AND sheet_id = ?)",
                personId, sheetId, personId, sheetId);
        jdbc.update("UPDATE person SET statement_count = statement_count - 1 WHERE id = ? AND sheet_id = ?"
                + " AND statement_count > 0", personId, sheetId);
        List<Object[]> prior = jdbc.query("SELECT s.due_total, s.statement_date FROM person_statement s"
                + " JOIN person p ON p.id = s.person_id WHERE s.person_id = ? AND s.sheet_id = ?"
                + " AND s.seq = p.statement_count",
                (rs, n) -> new Object[] { rs.getString("due_total"), rs.getDate("statement_date") }, personId, sheetId);
        jdbc.update("UPDATE person SET statement_total = ?, statement_date = ? WHERE id = ? AND sheet_id = ?",
                prior.isEmpty() ? null : prior.get(0)[0], prior.isEmpty() ? null : prior.get(0)[1], personId, sheetId);
    }

    // ---- statements as of a date -------------------------------------------------------------------------------

    /** Whether a change made on {@code madeOn} (the sheet's today then; null: before this history began) counts as
     *  of the end of {@code asOf}. */
    private static boolean madeBy(Date madeOn, LocalDate asOf) {
        return madeOn == null || !madeOn.toLocalDate().isAfter(asOf);
    }

    /** The rates as they stood at the end of a date: every rate set while the sheet's today was on or before it. */
    public Rates ratesAsOf(String sheetId, LocalDate asOf) {
        return withParents(sheetId, ownRatesAsOf(sheetId, asOf), parent -> ownRatesAsOf(parent, asOf));
    }

    private Rates ownRatesAsOf(String sheetId, LocalDate asOf) {
        Rates rates = new Rates();
        jdbc.query("SELECT grade, rate, from_date, to_date, made_on FROM rate_log WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    if (madeBy(rs.getDate("made_on"), asOf)) {
                        Date from = rs.getDate("from_date");
                        Date to = rs.getDate("to_date");
                        rates.put(rs.getString("grade"), from == null ? null : from.toLocalDate(),
                                rs.getBigDecimal("rate").setScale(2), to == null ? null : to.toLocalDate());
                    }
                }, sheetId);
        logRates(sheetId, rates, asOf);
        return rates;
    }

    /** The dated settings as they stood at the end of a date. */
    public DatedSettings settingsAsOf(String sheetId, LocalDate asOf) {
        DatedSettings settings = new DatedSettings();
        jdbc.query("SELECT setting_key, from_date, setting_value, made_on FROM setting_log WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    if (madeBy(rs.getDate("made_on"), asOf)) {
                        settings.put(rs.getString("setting_key"), rs.getDate("from_date").toLocalDate(),
                                rs.getBigDecimal("setting_value"));
                    }
                }, sheetId);
        return settings;
    }

    /** The terms in force on a date of the dated terms (null: none dated) over those from the beginning of time. */
    private static Integer termsOn(java.util.TreeMap<LocalDate, Integer> dated, Integer base, LocalDate date) {
        Map.Entry<LocalDate, Integer> e = dated == null || date == null ? null : dated.floorEntry(date);
        return e == null ? base : e.getValue();
    }

    /** The grades of the people as they stood at the end of a date. */
    public Grades gradesAsOf(String sheetId, LocalDate asOf) {
        Grades grades = new Grades();
        jdbc.query("SELECT id, grade FROM person WHERE sheet_id = ?",
                rs -> {
                    grades.put(rs.getLong("id"), null, rs.getString("grade"));
                }, sheetId);
        jdbc.query("SELECT person_id, from_date, grade, made_on FROM person_grade WHERE sheet_id = ?",
                rs -> {
                    if (madeBy(rs.getDate("made_on"), asOf)) {
                        grades.put(rs.getLong("person_id"), rs.getDate("from_date").toLocalDate(), rs.getString("grade"));
                    }
                }, sheetId);
        return grades;
    }

    /** Whether a person of the sheet had been added by the end of a date. */
    public boolean personAddedBy(String sheetId, long personId, LocalDate asOf) {
        List<Date> on = jdbc.query("SELECT added_on FROM person WHERE id = ? AND sheet_id = ?",
                (rs, n) -> rs.getDate("added_on"), personId, sheetId);
        return !on.isEmpty() && madeBy(on.get(0), asOf);
    }

    /** A person's figures as they stood at the end of a date: their due-total then, and for each of their claims
     *  that counted then the due a statement binds, late charge included (n/a: null); every other claim is absent. */
    public record AsOf(String dueTotal, Map<Long, BigDecimal> counting) {
    }

    /**
     * A person's figures as they stood at the end of {@code asOf}: every change made while the sheet's today was on or
     * before it counts, every later one does not, and the date stands in for the sheet's today in every figure (the
     * grade and rate in force, the floor, late charges, retirement, deferrals, the cap; a hold changes no figure).
     */
    public AsOf personAsOf(String sheetId, long pid, LocalDate asOf) {
        Rates rates = ratesAsOf(sheetId, asOf);
        DatedSettings settings = settingsAsOf(sheetId, asOf);
        Grades grades = gradesAsOf(sheetId, asOf);
        LocalDate policyDate = policyDate(sheetId);
        Map<String, LocalDate> byNumber = datesByNumber(sheetId);
        Map<Long, List<LoggedStatus>> statusLogs = statusLogs(sheetId);
        LocalDate[] retiredFrom = { null };
        jdbc.query("SELECT retired_from, retired_on FROM person WHERE id = ? AND sheet_id = ?",
                rs -> {
                    Date from = rs.getDate("retired_from");
                    if (from != null && madeBy(rs.getDate("retired_on"), asOf)) {
                        retiredFrom[0] = from.toLocalDate();
                    }
                }, pid, sheetId);
        if (retiredFrom[0] == null) {
            jdbc.query("SELECT from_date, to_date, retired_on FROM person_retirement WHERE sheet_id = ? AND person_id = ?"
                    + " ORDER BY id", rs -> {
                        if (madeBy(rs.getDate("retired_on"), asOf) && rs.getDate("to_date").toLocalDate().isAfter(asOf)) {
                            retiredFrom[0] = rs.getDate("from_date").toLocalDate();
                        }
                    }, sheetId, pid);
        }
        // the claims' bindings are those of the last statement, when it was taken by the end of the date
        List<Date> lastTaken = jdbc.query("SELECT s.taken_on FROM person_statement s JOIN person p ON p.id = s.person_id"
                + " WHERE s.person_id = ? AND s.sheet_id = ? AND s.seq = p.statement_count",
                (rs, n) -> rs.getDate("taken_on"), pid, sheetId);
        boolean bindingsThen = lastTaken.isEmpty() || madeBy(lastTaken.get(0), asOf);
        Map<Long, BigDecimal> counting = new LinkedHashMap<>();
        BigDecimal[] dueSum = { BigDecimal.ZERO.setScale(2) };
        boolean[] frozen = { false };
        LocalDate[] latestCounting = { null };
        jdbc.query("SELECT id, amount, claim_date, settled_due, stated, stated_due, corrects, due_by, deferred_until,"
                + " deferred_on, rate_seq, waived, stated_whole FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY COALESCE(listed, id) DESC, id DESC",
                rs -> {
                    long cid = rs.getLong("id");
                    ClaimStatus status = statusOn(statusLogs.getOrDefault(cid, List.of()), asOf);
                    if (status == null || !status.counts()) {
                        return; // added after the date, or not counting then
                    }
                    BigDecimal amount = rs.getBigDecimal("amount").setScale(2);
                    LocalDate date = rs.getDate("claim_date").toLocalDate();
                    String claimGrade = grades.on(pid, date);
                    BigDecimal rate = rates.forClaim(rs.getLong("rate_seq")).on(claimGrade, date);
                    BigDecimal settledDue = rs.getBigDecimal("settled_due");
                    BigDecimal fixed = status == ClaimStatus.SETTLED && settledDue != null ? settledDue.setScale(2) : null;
                    boolean stated = bindingsThen && rs.getBoolean("stated");
                    BigDecimal statedDue = rs.getBigDecimal("stated_due");
                    boolean binding = stated;
                    BigDecimal bound = fixed != null ? fixed : binding && statedDue != null ? statedDue.setScale(2) : null;
                    RoundingMode mode = rounding(settings, roundingDate(date, rs.getString("corrects"), byNumber), policyDate, asOf);
                    String figure = bound != null ? bound.toPlainString() : binding ? NA : figure(amount, rate, mode);
                    Date storedDueBy = rs.getDate("due_by");
                    LocalDate dueBy = storedDueBy != null ? storedDueBy.toLocalDate()
                            : date.plusDays(settings.terms(date));
                    Date storedUntil = rs.getDate("deferred_until");
                    boolean deferred = !stated && storedUntil != null && madeBy(rs.getDate("deferred_on"), asOf)
                            && deferred(status, storedUntil.toLocalDate(), asOf);
                    LocalDate lateFrom = dueBy.plusDays(settings.graceFor(claimGrade, date));
                    boolean overdue = status.live() && !deferred && lateFrom.isBefore(asOf);
                    String due = figure;
                    // a claim bound to its due as shown (late charge included) keeps it as it is while bound
                    boolean whole = fixed == null && binding && rs.getBoolean("stated_whole");
                    if (fixed == null && !whole) {
                        BigDecimal late = overdue && !NA.equals(figure) && amount.signum() >= 0
                                && !rs.getBoolean("waived")
                                ? lateCharge(new BigDecimal(floored(figure, amount, settings.floor(date))), settings, lateFrom, asOf, mode) : null;
                        due = liveDue(figure, amount, settings.floor(date), late);
                    }
                    boolean held = retiredOut(retiredFrom[0], status, stated, asOf);
                    if (deferred || !counts(status, held)) {
                        return;
                    }
                    counting.put(cid, NA.equals(due) ? null : new BigDecimal(due));
                    if (latestCounting[0] == null || date.isAfter(latestCounting[0])) {
                        latestCounting[0] = date;
                    }
                    if (!NA.equals(due)) {
                        dueSum[0] = dueSum[0].add(new BigDecimal(due));
                        if (bound != null || !claimGrade.equals(grades.on(pid, asOf)) || !date.isAfter(asOf)) {
                            frozen[0] = true;
                        }
                    }
                }, sheetId, pid);
        BigDecimal cap = settings.cap(latestCounting[0] != null ? latestCounting[0] : asOf);
        String dueTotal;
        if (rates.on(grades.on(pid, asOf), asOf) == null && !frozen[0]) {
            dueTotal = NA;
        } else if (cap != null && dueSum[0].compareTo(cap) > 0) {
            dueTotal = cap.toPlainString();
        } else {
            dueTotal = dueSum[0].toPlainString();
        }
        return new AsOf(dueTotal, counting);
    }

    // ---- cloning a sheet ------------------------------------------------------------------------------------------

    /** The stored (not generated, not identity) columns of a table, in table order. */
    private List<String> storedColumns(String table) {
        return jdbc.queryForList("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = SCHEMA()"
                + " AND TABLE_NAME = ? AND IS_GENERATED = 'NEVER' AND COLUMN_NAME <> 'ID' ORDER BY ORDINAL_POSITION",
                String.class, table.toUpperCase());
    }

    /** Insert a row into a table from a row read from it, with some values replaced; the new id (null without one). */
    private Long insertCopy(String table, Map<String, Object> row, Map<String, Object> replaced, boolean keyed) {
        List<String> cols = storedColumns(table);
        List<Object> values = new ArrayList<>();
        for (String c : cols) {
            values.add(replaced.containsKey(c) ? replaced.get(c) : row.get(c));
        }
        String sql = "INSERT INTO " + table + " (" + String.join(", ", cols) + ") VALUES ("
                + String.join(", ", java.util.Collections.nCopies(cols.size(), "?")) + ")";
        if (!keyed) {
            jdbc.update(sql, values.toArray());
            return null;
        }
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(sql, new String[] { "ID" });
            for (int i = 0; i < values.size(); i++) {
                ps.setObject(i + 1, values.get(i));
            }
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    private static long idOf(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).longValue();
    }

    /** Copy every row of a sheet's table to another sheet, with some values replaced (an optional ordering). */
    private void copyRows(String table, String from, String to, String orderBy, Map<String, Object> replaced) {
        Map<String, Object> with = new HashMap<>(replaced);
        with.put("SHEET_ID", to);
        for (Map<String, Object> row : jdbc.queryForList("SELECT * FROM " + table + " WHERE sheet_id = ?"
                + (orderBy == null ? "" : " ORDER BY " + orderBy), from)) {
            insertCopy(table, row, with, false);
        }
    }

    /** Copy the rows of a sheet's table referring to a person, pool or claim, with those ids mapped to the copies. */
    private void copyMappedRows(String table, String from, String to, String orderBy, Map<String, Map<Long, Long>> maps,
            Map<String, Object> replaced) {
        for (Map<String, Object> row : jdbc.queryForList("SELECT * FROM " + table + " WHERE sheet_id = ?"
                + (orderBy == null ? "" : " ORDER BY " + orderBy), from)) {
            Map<String, Object> with = new HashMap<>(replaced);
            with.put("SHEET_ID", to);
            boolean keep = true;
            for (Map.Entry<String, Map<Long, Long>> m : maps.entrySet()) {
                Object v = row.get(m.getKey());
                if (v != null) {
                    Long mapped = m.getValue().get(((Number) v).longValue());
                    if (mapped == null) {
                        keep = false;
                    }
                    with.put(m.getKey(), mapped);
                }
            }
            if (keep) {
                insertCopy(table, row, with, false);
            }
        }
    }

    /**
     * Clone a sheet to another id that was never used (see {@link ApplyClone}). The clone gets the sheet's today,
     * settings, roles, delegations, permissions, rates, holidays, void reasons, templates, tags, people (grades, terms,
     * contacts, aliases, holds, retirements, patrons; in the sheet's list order), pools, periods (all open) and claims
     * (status, frozen figures, dates, notes, references, tags, logs, comments). Statements are not copied: no claim
     * of the clone is bound by one. Numbered claims are numbered afresh by the clone's own numbering, in the order
     * they were opened (the sheet's today when opened, then the order they were added to the clone). Watches, locks,
     * the parent sheet, period figures and the as-of history are not copied.
     */
    public void cloneSheet(String from, String to) {
        Map<String, Object> sheetRow = jdbc.queryForMap("SELECT * FROM sheet WHERE id = ?", from);
        Map<String, Object> sheetWith = new HashMap<>();
        sheetWith.put("LAST_CLAIM_NUMBER", 0);
        sheetWith.put("ARCHIVED", Boolean.FALSE);
        List<String> sheetCols = storedColumns("sheet");
        List<Object> sheetValues = new ArrayList<>();
        sheetValues.add(to);
        for (String c : sheetCols) {
            sheetValues.add(sheetWith.containsKey(c) ? sheetWith.get(c) : sheetRow.get(c));
        }
        jdbc.update("INSERT INTO sheet (ID, " + String.join(", ", sheetCols) + ") VALUES (?, "
                + String.join(", ", java.util.Collections.nCopies(sheetCols.size(), "?")) + ")", sheetValues.toArray());
        Map<String, Object> none = Map.of();
        copyRows("sheet_setting", from, to, "setting_key, from_date", none);
        copyRows("pot_history", from, to, "set_on", none);
        copyRows("setting_log", from, to, "id", none);
        copyRows("sheet_permission", from, to, "action", none);
        copyRows("sheet_role", from, to, null, none);
        copyRows("sheet_delegation", from, to, "id", none);
        jdbc.update("INSERT INTO sheet_source (clone_id, source_id) VALUES (?, ?)", to, from);
        copyRows("rate", from, to, null, none);
        copyRows("rate_log", from, to, "id", none);
        copyRows("rate_version", from, to, "id", none);
        copyRows("holiday", from, to, "id", none);
        copyRows("grade_retired", from, to, null, none);
        copyRows("void_reason", from, to, "id", none);
        copyRows("claim_template", from, to, "id", none);
        copyRows("sheet_tag", from, to, null, none);
        Map<String, Object> period = new HashMap<>();
        period.put("CLOSED", Boolean.FALSE);
        period.put("SOFT", Boolean.FALSE);
        period.put("CLOSED_TOTAL", null);
        copyRows("period", from, to, "id", period);

        // people, in list order
        Map<Long, Long> people = new LinkedHashMap<>();
        Map<String, Object> person = new HashMap<>();
        person.put("SHEET_ID", to);
        person.put("LIST_POSITION", null);
        person.put("STATEMENT_COUNT", 0);
        person.put("STATEMENT_TOTAL", null);
        person.put("STATEMENT_DATE", null);
        for (long pid : personOrder(from)) {
            Map<String, Object> row = jdbc.queryForMap("SELECT * FROM person WHERE id = ? AND sheet_id = ?", pid, from);
            people.put(pid, insertCopy("person", row, person, true));
        }
        Map<String, Map<Long, Long>> byPerson = Map.of("PERSON_ID", people);
        copyMappedRows("person_grade", from, to, "person_id, from_date", byPerson, none);
        copyMappedRows("person_terms", from, to, "person_id, from_date", byPerson, none);
        copyMappedRows("person_hold", from, to, "id", byPerson, none);
        copyMappedRows("person_retirement", from, to, "id", byPerson, none);
        copyMappedRows("person_alias", from, to, "id", byPerson, none);
        // patrons keep the order they were named in (each takes a fresh "named" in that order)
        for (Map<String, Object> row : jdbc.queryForList("SELECT person_id, patron_id FROM patron WHERE sheet_id = ?"
                + " ORDER BY named", from)) {
            Long p = people.get(idOf(row, "PERSON_ID"));
            Long q = people.get(idOf(row, "PATRON_ID"));
            if (p != null && q != null) {
                addPatron(to, p, q);
            }
        }

        // pools, then their members
        Map<Long, Long> pools = new HashMap<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT * FROM pool WHERE sheet_id = ? ORDER BY id", from)) {
            pools.put(idOf(row, "ID"), insertCopy("pool", row, Map.of("SHEET_ID", to), true));
        }
        copyMappedRows("pool_member", from, to, "id", Map.of("POOL_ID", pools, "PERSON_ID", people, "MEMBER_POOL_ID",
                pools), none);

        // crews (their leads mapped), then their members
        Map<Long, Long> crews = new HashMap<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT * FROM crew WHERE sheet_id = ? ORDER BY id", from)) {
            Map<String, Object> with = new HashMap<>();
            with.put("SHEET_ID", to);
            Object lead = row.get("LEAD_ID");
            with.put("LEAD_ID", lead == null ? null : people.get(((Number) lead).longValue()));
            crews.put(idOf(row, "ID"), insertCopy("crew", row, with, true));
        }
        copyMappedRows("crew_member", from, to, "id", Map.of("CREW_ID", crews, "PERSON_ID", people), none);

        // claims, person by person in list order, each person's in the order added
        Map<Long, Long> claims = new LinkedHashMap<>();
        Map<String, Object> claim = new HashMap<>();
        claim.put("SHEET_ID", to);
        claim.put("NUMBER", null);
        claim.put("STATED", Boolean.FALSE);
        claim.put("STATED_DUE", null);
        claim.put("LOCKED_BY", null);
        List<Map<String, Object>> originals = new ArrayList<>();
        for (Map.Entry<Long, Long> p : people.entrySet()) {
            for (Map<String, Object> row : jdbc.queryForList("SELECT * FROM claim WHERE sheet_id = ? AND person_id = ?"
                    + " ORDER BY id", from, p.getKey())) {
                Map<String, Object> with = new HashMap<>(claim);
                with.put("PERSON_ID", p.getValue());
                claims.put(idOf(row, "ID"), insertCopy("claim", row, with, true));
                originals.add(row);
            }
        }
        // listed in the same order as on the sheet
        List<Map<String, Object>> listing = new ArrayList<>(originals);
        listing.sort(java.util.Comparator
                .comparingLong((Map<String, Object> r) -> r.get("LISTED") == null ? idOf(r, "ID") : idOf(r, "LISTED"))
                .thenComparingLong(r -> idOf(r, "ID")));
        long place = 0;
        for (Map<String, Object> r : listing) {
            jdbc.update("UPDATE claim SET listed = ? WHERE id = ? AND sheet_id = ?", ++place, claims.get(idOf(r, "ID")),
                    to);
        }
        Map<String, Map<Long, Long>> byClaim = Map.of("CLAIM_ID", claims);
        copyMappedRows("claim_log", from, to, "id", byClaim, none);
        copyMappedRows("claim_comment", from, to, "id", byClaim, none);
        copyMappedRows("claim_line", from, to, "id", byClaim, none);

        // number afresh, in the order opened
        Map<Long, LocalDate> openedOn = new HashMap<>();
        jdbc.query("SELECT claim_id, MIN(log_date) AS opened FROM claim_log WHERE sheet_id = ? AND status = 'OPEN'"
                + " GROUP BY claim_id", rs -> {
                    openedOn.put(rs.getLong("claim_id"), rs.getDate("opened").toLocalDate());
                }, to);
        List<Map<String, Object>> numbered = new ArrayList<>(originals.stream().filter(r -> r.get("NUMBER") != null)
                .toList());
        numbered.sort(java.util.Comparator
                .comparing((Map<String, Object> r) -> openedOn.getOrDefault(claims.get(idOf(r, "ID")), LocalDate.MAX))
                .thenComparingLong(r -> claims.get(idOf(r, "ID"))));
        Map<String, String> renumbered = new HashMap<>();
        for (Map<String, Object> r : numbered) {
            renumbered.put(r.get("NUMBER").toString(), numberClaim(to, claims.get(idOf(r, "ID"))));
        }
        for (Map<String, Object> r : originals) {
            Object corrects = r.get("CORRECTS");
            Object splitFrom = r.get("SPLIT_FROM");
            if (corrects != null || splitFrom != null) {
                jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ? AND sheet_id = ?",
                        corrects == null ? null : renumbered.getOrDefault(corrects.toString(), corrects.toString()),
                        splitFrom == null ? null : renumbered.getOrDefault(splitFrom.toString(), splitFrom.toString()),
                        claims.get(idOf(r, "ID")), to);
            }
        }
    }

    /** The last rollover of a sheet, kept so it can be undone: who, on which sheet-today, the old fiscal year, the
     *  periods it generated and the openings it added (period name to person id to amount). */
    public record LastRollover(String by, LocalDate on, String fy, List<String> periods,
            Map<String, Map<Long, BigDecimal>> openings) {
    }

    /** Records the sheet's last rollover, replacing the one before. */
    public void saveLastRollover(String sheetId, String by, LocalDate on, String fy, List<String> periods,
            Map<String, Map<Long, BigDecimal>> openings) {
        clearLastRollover(sheetId);
        jdbc.update("INSERT INTO rollover_last (sheet_id, made_by, made_on, fy, periods) VALUES (?, ?, ?, ?, ?)",
                sheetId, by, Date.valueOf(on), fy, String.join(",", periods));
        for (Map.Entry<String, Map<Long, BigDecimal>> p : openings.entrySet()) {
            for (Map.Entry<Long, BigDecimal> e : p.getValue().entrySet()) {
                jdbc.update("INSERT INTO rollover_last_opening (sheet_id, period_name, person_id, amount)"
                        + " VALUES (?, ?, ?, ?)", sheetId, p.getKey(), e.getKey(), e.getValue());
            }
        }
    }

    /** The sheet's last rollover not yet undone, or null when none. */
    public LastRollover lastRollover(String sheetId) {
        List<LastRollover> found = jdbc.query("SELECT made_by, made_on, fy, periods FROM rollover_last WHERE sheet_id = ?",
                (rs, n) -> {
                    String names = rs.getString("periods");
                    return new LastRollover(rs.getString("made_by"), rs.getDate("made_on").toLocalDate(),
                            rs.getString("fy"), names == null || names.isEmpty() ? List.of() : List.of(names.split(",")),
                            new LinkedHashMap<>());
                }, sheetId);
        if (found.isEmpty()) {
            return null;
        }
        LastRollover last = found.get(0);
        jdbc.query("SELECT period_name, person_id, amount FROM rollover_last_opening WHERE sheet_id = ?", rs -> {
            last.openings().computeIfAbsent(rs.getString("period_name"), k -> new LinkedHashMap<>())
                    .put(rs.getLong("person_id"), rs.getBigDecimal("amount").setScale(2));
        }, sheetId);
        return last;
    }

    /** Forgets the sheet's last rollover. */
    public void clearLastRollover(String sheetId) {
        jdbc.update("DELETE FROM rollover_last_opening WHERE sheet_id = ?", sheetId);
        jdbc.update("DELETE FROM rollover_last WHERE sheet_id = ?", sheetId);
    }

    /** Takes an amount back from a person's opening balance for a period, removing it when nothing is left. */
    public void takeOpening(String sheetId, long personId, String period, BigDecimal amount) {
        jdbc.update("UPDATE person_opening SET amount = amount - ? WHERE sheet_id = ? AND period_name = ?"
                + " AND person_id = ?", amount, sheetId, period, personId);
        jdbc.update("DELETE FROM person_opening WHERE sheet_id = ? AND period_name = ? AND person_id = ? AND amount = 0",
                sheetId, period, personId);
    }

    /** Removes a period of the sheet, with the figures fixed for it. */
    public void removePeriod(String sheetId, String name) {
        jdbc.update("DELETE FROM person_period_due WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM period_pool_cut WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM period WHERE sheet_id = ? AND name = ?", sheetId, name);
    }
}
