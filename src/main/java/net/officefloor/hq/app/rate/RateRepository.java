package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

/** Data access for the rates of each grade on a sheet, each in force from its from-date. */
@Repository
public class RateRepository {

    private static final String COLUMNS = "SELECT sheet_id, grade, pct, from_date, to_date FROM rate ";

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Rate map(ResultSet rs, int n) throws SQLException {
        return new Rate(rs.getString("sheet_id"), rs.getString("grade"), rs.getBigDecimal("pct").setScale(2),
                rs.getObject("from_date", LocalDate.class), rs.getObject("to_date", LocalDate.class));
    }

    /** The rates set on the sheet, by grade, then from-date (one with none first). */
    public List<Rate> list(String sheetId) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? ORDER BY grade, from_date NULLS FIRST",
                RateRepository::map, sheetId);
    }

    /** The grade's rate with exactly this from-date (null: the one from the beginning of time). */
    public Optional<Rate> find(String sheetId, String grade, LocalDate from) {
        return (from == null
                ? jdbc.query(COLUMNS + "WHERE sheet_id = ? AND grade = ? AND from_date IS NULL",
                        RateRepository::map, sheetId, grade)
                : jdbc.query(COLUMNS + "WHERE sheet_id = ? AND grade = ? AND from_date = ?",
                        RateRepository::map, sheetId, grade, from))
                .stream().findFirst();
    }

    /**
     * The grade's rate in force on a date on the sheet: its own, else (when it has none in force then) its parent's,
     * then the parent's parent, up to {@link #ANCESTORS} levels up (none when no sheet has one in force).
     */
    public Optional<Rate> findOn(String sheetId, String grade, LocalDate date) {
        if (date == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(rateOn(effective(sheetId), grade, date));
    }

    /**
     * As {@link #findOn(String, String, LocalDate)}, for the claim with id {@code claimId}: a forward-only rate saved
     * after the claim was added does not apply to it (null: a claim not yet added, which every rate applies to).
     */
    public Optional<Rate> findOn(String sheetId, String grade, LocalDate date, Long claimId) {
        if (date == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(book(sheetId).on(grade, date, claimId));
    }

    /** How many sheets up the parent chain a rate is looked for. */
    public static final int ANCESTORS = 3;

    /** The setting naming a sheet's parent sheet (undated). */
    public static final String PARENT_KEY = "parent";

    /**
     * The sheets a rate is looked for on after the sheet itself, in order: its parents, nearest first, up to
     * {@link #ANCESTORS}; then, when it was cloned, the sheet it was cloned from followed by that sheet's own (its
     * parents, then its source, and so on). A sheet seen already is not looked at again. The parent and source are not
     * dated: they are read from the live store, also while the sheet is shown as of a date.
     */
    public List<String> ancestors(String sheetId) {
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(sheetId);
        String sheet = sheetId;
        while (sheet != null) {
            int levels = 0;
            String next = parentOf(sheet);
            while (next != null && !next.isEmpty() && levels < ANCESTORS && seen.add(next)) {
                out.add(next);
                levels++;
                next = parentOf(next);
            }
            String source = sourceOf(sheet);
            sheet = source != null && !source.isEmpty() && seen.add(source) ? source : null;
            if (sheet != null) {
                out.add(sheet);
            }
        }
        return out;
    }

    /** The sheet the sheet was cloned from, as the live store holds it (null: not a clone). */
    public String sourceOf(String sheetId) {
        List<String> found = jdbc.query("SELECT cloned_from FROM PUBLIC.sheet WHERE id = ?",
                (rs, n) -> rs.getString(1), sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The sheet's parent sheet as the live store holds it (null: none). */
    public String parentOf(String sheetId) {
        return jdbc.query("SELECT setting_value FROM PUBLIC.sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, n) -> rs.getString(1), sheetId, PARENT_KEY).stream().findFirst().orElse(null);
    }

    /**
     * The rates in force on the sheet, by grade then from-date, its parent's (and theirs, up to {@link #ANCESTORS} levels)
     * filling every date on which the sheet has none of its own for a grade. With no parent: the sheet's own rates.
     * Read with the same rule as the sheet's own list: the latest from-date on or before a date, through its to-date.
     */
    public List<Rate> effective(String sheetId) {
        List<Rate> own = list(sheetId);
        List<String> ancestors = ancestors(sheetId);
        if (ancestors.isEmpty()) {
            return own;
        }
        List<List<Rate>> chain = new ArrayList<>();
        chain.add(own);
        for (String a : ancestors) {
            // while the sheet is shown as of a date, each parent's rates as they stood then
            String schema = net.officefloor.hq.app.history.AsOfSchema.ancestorSchema(a);
            chain.add(schema == null ? List.of()
                    : jdbc.query("SELECT sheet_id, grade, pct, from_date, to_date FROM " + schema + ".rate WHERE sheet_id = ? "
                            + "ORDER BY grade, from_date NULLS FIRST", RateRepository::map, a));
        }
        return merge(sheetId, chain);
    }

    /** One stored version of a grade's rate for a from-date; {@code afterClaim} non-null when it is forward-only. */
    private record Stored(String sheetId, String grade, LocalDate from, LocalDate to, BigDecimal pct, int version,
            Long afterClaim) {
        boolean appliesTo(Long claimId) {
            return claimId == null || afterClaim == null || afterClaim < claimId;
        }
    }

    private static Stored mapStored(ResultSet rs, int n) throws SQLException {
        long after = rs.getLong("after_claim");
        return new Stored(rs.getString("sheet_id"), rs.getString("grade"), rs.getObject("from_date", LocalDate.class),
                rs.getObject("to_date", LocalDate.class), rs.getBigDecimal("pct").setScale(2), rs.getInt("version"),
                rs.wasNull() ? null : after);
    }

    /** Every version of the sheet's rates (the ones in force and the ones they replaced), from {@code schema} (null: the thread's). */
    private List<Stored> stored(String schema, String sheetId) {
        String prefix = schema == null ? "" : schema + ".";
        return jdbc.query("SELECT sheet_id, grade, from_date, to_date, pct, version, after_claim FROM " + prefix
                + "rate WHERE sheet_id = ? UNION ALL SELECT sheet_id, grade, from_date, to_date, pct, version, after_claim FROM "
                + prefix + "rate_version WHERE sheet_id = ?", RateRepository::mapStored, sheetId, sheetId);
    }

    /**
     * The rates of the sheet (its parents' filling in, as {@link #effective}) as they apply to each claim: a
     * forward-only rate applies only to the claims added after it was saved; the claims already there keep the
     * version that applied to them.
     */
    public RateBook book(String sheetId) {
        List<List<Stored>> chain = new ArrayList<>();
        chain.add(stored(null, sheetId));
        for (String a : ancestors(sheetId)) {
            String schema = net.officefloor.hq.app.history.AsOfSchema.ancestorSchema(a);
            chain.add(schema == null ? List.of() : stored(schema, a));
        }
        return new RateBook(sheetId, chain);
    }

    /** The rates as they apply to each claim on a sheet; see {@link RateRepository#book}. */
    public static final class RateBook {
        private final String sheetId;
        private final List<List<Stored>> chain;
        /** The distinct claim ids after which a forward-only version applies, ascending. */
        private final long[] thresholds;
        private final Map<Integer, List<Rate>> byClass = new HashMap<>();

        private RateBook(String sheetId, List<List<Stored>> chain) {
            this.sheetId = sheetId;
            this.chain = chain;
            this.thresholds = chain.stream().flatMap(List::stream).map(Stored::afterClaim)
                    .filter(java.util.Objects::nonNull).mapToLong(Long::longValue).distinct().sorted().toArray();
        }

        /** Which class of claims the claim falls in: how many thresholds lie below its id (all, for null). */
        private int classOf(Long claimId) {
            if (claimId == null) {
                return thresholds.length;
            }
            int k = 0;
            while (k < thresholds.length && thresholds[k] < claimId) {
                k++;
            }
            return k;
        }

        /** How many classes of claims see different rates. */
        public int classes() {
            return thresholds.length + 1;
        }

        /** The claim ids class {@code k} covers: above {@code after} (null: no bound) and up to {@code through} (null: no bound). */
        public Long classAfter(int k) {
            return k == 0 ? null : thresholds[k - 1];
        }

        public Long classThrough(int k) {
            return k == thresholds.length ? null : thresholds[k];
        }

        /** The rates in force for claims of class {@code k}, by grade then from-date. */
        public List<Rate> ratesOfClass(int k) {
            return byClass.computeIfAbsent(k, c -> {
                Long probe = c == thresholds.length ? null : (c == 0 ? Long.valueOf(Long.MIN_VALUE) : thresholds[c - 1] + 1);
                List<List<Rate>> lists = new ArrayList<>();
                for (List<Stored> l : chain) {
                    lists.add(visible(l, probe));
                }
                return lists.size() == 1 ? lists.get(0) : merge(sheetId, lists);
            });
        }

        /** The rates that apply to the claim with id {@code claimId} (null: the rates in force). */
        public List<Rate> rates(Long claimId) {
            return ratesOfClass(classOf(claimId));
        }

        /** The grade's rate on a date for the claim with id {@code claimId} (null: the rate in force). */
        public Rate on(String grade, LocalDate date, Long claimId) {
            return rateOn(rates(claimId), grade, date);
        }

        /** For each grade and from-date, the newest version that applies to the claim. */
        private static List<Rate> visible(List<Stored> versions, Long claimId) {
            Map<String, Stored> newest = new HashMap<>();
            for (Stored s : versions) {
                if (!s.appliesTo(claimId)) {
                    continue;
                }
                String key = s.grade() + "|" + s.from();
                Stored had = newest.get(key);
                if (had == null || had.version() < s.version()) {
                    newest.put(key, s);
                }
            }
            return newest.values().stream()
                    .map(s -> new Rate(s.sheetId(), s.grade(), s.pct(), s.from(), s.to()))
                    .sorted(Comparator.comparing(Rate::grade)
                            .thenComparing(Rate::from, Comparator.nullsFirst(Comparator.naturalOrder())))
                    .toList();
        }
    }

    /** The sheet's own rates (first) with its parents' filling every date it has none of its own for a grade. */
    private static List<Rate> merge(String sheetId, List<List<Rate>> chain) {
        Set<String> grades = new TreeSet<>();
        chain.forEach(l -> l.forEach(r -> grades.add(r.grade())));
        List<Rate> out = new ArrayList<>();
        for (String grade : grades) {
            TreeSet<LocalDate> breaks = new TreeSet<>();
            for (List<Rate> l : chain) {
                for (Rate r : l) {
                    if (!r.grade().equals(grade)) continue;
                    if (r.from() != null) breaks.add(r.from());
                    if (r.to() != null) breaks.add(r.to().plusDays(1));
                }
            }
            List<LocalDate> starts = new ArrayList<>();
            starts.add(null);
            starts.addAll(breaks);
            Rate last = null;
            for (int i = 0; i < starts.size(); i++) {
                LocalDate from = starts.get(i);
                LocalDate to = i + 1 < starts.size() ? starts.get(i + 1).minusDays(1) : null;
                LocalDate probe = from != null ? from : (breaks.isEmpty() ? LocalDate.EPOCH : breaks.first().minusDays(1));
                Rate found = null;
                for (List<Rate> l : chain) {
                    found = rateOn(l, grade, probe);
                    if (found != null) break;
                }
                if (found == null) {
                    last = null;
                    continue;
                }
                if (last != null && last.pct().compareTo(found.pct()) == 0) {
                    last = new Rate(sheetId, grade, last.pct(), last.from(), to);
                    out.set(out.size() - 1, last);
                } else {
                    last = new Rate(sheetId, grade, found.pct(), from, to);
                    out.add(last);
                }
            }
        }
        return out;
    }

    /** The grade's rate in force on a date among a list of rates (null when none). */
    public static Rate rateOn(List<Rate> rates, String grade, LocalDate date) {
        if (date == null) {
            return null;
        }
        return rates.stream()
                .filter(r -> r.grade().equals(grade) && (r.from() == null || !r.from().isAfter(date)))
                .max(Comparator.comparing(Rate::from, Comparator.nullsFirst(Comparator.naturalOrder())))
                .filter(r -> r.appliesThrough(date)).orElse(null);
    }

    /**
     * Set the grade's rate for this from-date on the sheet. When one is already there, it is kept as an older version
     * and the new value is stored as the next version (the one in force).
     */
    public void set(String sheetId, String grade, BigDecimal pct, LocalDate from, LocalDate to) {
        set(sheetId, grade, pct, from, to, false);
    }

    /**
     * As {@link #set(String, String, BigDecimal, LocalDate, LocalDate)}; {@code forwardOnly}: the new version applies
     * only to claims added after now (those already in the store keep the rates that applied to them).
     */
    public void set(String sheetId, String grade, BigDecimal pct, LocalDate from, LocalDate to, boolean forwardOnly) {
        Long afterClaim = forwardOnly
                ? jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM claim", Long.class)
                : null;
        String match = from == null ? "from_date IS NULL" : "from_date = ?";
        Object[] args = from == null ? new Object[] { sheetId, grade } : new Object[] { sheetId, grade, from };
        List<Integer> current = jdbc.query("SELECT version FROM rate WHERE sheet_id = ? AND grade = ? AND " + match,
                (rs, n) -> rs.getInt(1), args);
        int version = 1;
        if (!current.isEmpty()) {
            version = current.get(0) + 1;
            jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, pct, to_date, after_claim)"
                    + " SELECT sheet_id, grade, from_date, version, pct, to_date, after_claim FROM rate WHERE sheet_id = ? AND grade = ? AND "
                    + match, args);
            jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ? AND " + match, args);
        }
        jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, version, after_claim)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", sheetId, grade, pct, from, to, version, afterClaim);
    }

    /**
     * Withdraw the newest version of the grade's rate for this from-date: the version before it (the newest kept in
     * rate_version) becomes the one in force again; with none, the rate is removed.
     */
    public void withdraw(String sheetId, String grade, LocalDate from) {
        String match = from == null ? "from_date IS NULL" : "from_date = ?";
        Object[] args = from == null ? new Object[] { sheetId, grade } : new Object[] { sheetId, grade, from };
        jdbc.update("DELETE FROM rate WHERE sheet_id = ? AND grade = ? AND " + match, args);
        List<Long> previous = jdbc.query("SELECT id FROM rate_version WHERE sheet_id = ? AND grade = ? AND " + match
                + " ORDER BY version DESC, id DESC LIMIT 1", (rs, n) -> rs.getLong(1), args);
        if (!previous.isEmpty()) {
            long id = previous.get(0);
            jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, version, after_claim)"
                    + " SELECT sheet_id, grade, pct, from_date, to_date, version, after_claim FROM rate_version WHERE id = ?", id);
            jdbc.update("DELETE FROM rate_version WHERE id = ?", id);
        }
    }

    /** The version number of each of the sheet's rates (the newest, in force), keyed by grade and from-key. */
    public Map<String, Integer> versions(String sheetId) {
        Map<String, Integer> out = new HashMap<>();
        jdbc.query("SELECT grade, from_key, version FROM rate WHERE sheet_id = ?",
                (RowCallbackHandler) rs -> out.put(
                        versionKey(rs.getString("grade"), rs.getString("from_key")), rs.getInt("version")), sheetId);
        return out;
    }

    /** The key of a rate in {@link #versions}. */
    public static String versionKey(String grade, String fromKey) {
        return grade + "-" + fromKey;
    }
}
