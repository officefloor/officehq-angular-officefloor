package net.officefloor.hq.app.history;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.Dues;
import net.officefloor.hq.app.person.GradeFrom;
import net.officefloor.hq.app.person.HoldSpan;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.setting.SettingsRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * The history of the rows that make a person's figures, each version recorded with the sheet's today when it was
 * made (see V42__row_history.sql). {@link #capture} records whatever changed since the last capture under the sheet's
 * current today; {@link #asOf} rebuilds the sheet as it stood at the end of a date.
 */
@Repository
public class SheetHistory {

    /** A tracked table: how to read the sheet's rows of it, and how many leading columns make a row's key. */
    private record Tracked(String name, String sql, int keyColumns) {
    }

    private static final List<Tracked> TRACKED = List.of(
            new Tracked("claim", "SELECT id, person_id, amount, claim_date, note, status, claim_number, settled_due, stated,"
                    + " stated_due, corrects, due_by, deferred_until, waived, held FROM claim WHERE sheet_id = ?", 1),
            new Tracked("person", "SELECT id, name, grade, retired_from, terms FROM person WHERE sheet_id = ?", 1),
            new Tracked("person_grade", "SELECT pg.person_id, pg.from_date, pg.grade FROM person_grade pg"
                    + " JOIN person p ON p.id = pg.person_id WHERE p.sheet_id = ?", 2),
            new Tracked("person_hold", "SELECT ph.id, ph.person_id, ph.from_date, ph.to_date FROM person_hold ph"
                    + " JOIN person p ON p.id = ph.person_id WHERE p.sheet_id = ?", 1),
            new Tracked("rate", "SELECT grade, from_date, pct, to_date FROM rate WHERE sheet_id = ?", 2),
            new Tracked("setting_dated", "SELECT setting_key, from_date, setting_value FROM sheet_setting_dated"
                    + " WHERE sheet_id = ?", 2),
            new Tracked("setting", "SELECT setting_key, setting_value FROM sheet_setting WHERE sheet_id = ?", 1));

    private static final char SEP = '\u001F';
    private static final String NULL = "\u0000";

    private final JdbcTemplate jdbc;

    private final SheetTables tables;

    public SheetHistory(JdbcTemplate jdbc, SheetTables tables) {
        this.jdbc = jdbc;
        this.tables = tables;
    }

    /** Record, under the sheet's today, every tracked row that changed (or was added or removed) since the last capture. */
    public void capture(String sheetId) {
        LocalDate today = jdbc.query("SELECT today FROM sheet WHERE id = ?", (rs, n) -> rs.getObject(1, LocalDate.class),
                sheetId).stream().findFirst().orElse(null);
        if (today == null) {
            return;
        }
        List<Tracked> tracked = new ArrayList<>(TRACKED);
        for (SheetTables.Table t : tables.all()) {
            if (t.sheetFilter() != null) {
                tracked.add(new Tracked(SheetTables.FULL + t.name(), t.selectSql(), t.keyColumns()));
            }
        }
        for (Tracked t : tracked) {
            Map<String, String> now = new LinkedHashMap<>();
            jdbc.query(t.sql(), rs -> {
                int cols = rs.getMetaData().getColumnCount();
                List<String> values = new ArrayList<>();
                for (int i = 1; i <= cols; i++) {
                    String v = rs.getString(i);
                    values.add(v == null ? NULL : v);
                }
                now.put(String.join(String.valueOf(SEP), values.subList(0, t.keyColumns())),
                        String.join(String.valueOf(SEP), values));
            }, sheetId);
            Map<String, String> last = new HashMap<>();
            jdbc.query("SELECT h.row_key, h.data FROM row_history h WHERE h.sheet_id = ? AND h.tbl = ? AND h.id ="
                    + " (SELECT MAX(x.id) FROM row_history x WHERE x.sheet_id = h.sheet_id AND x.tbl = h.tbl AND x.row_key = h.row_key)",
                    rs -> {
                        last.put(rs.getString(1), rs.getString(2));
                    }, sheetId, t.name());
            for (Map.Entry<String, String> e : now.entrySet()) {
                if (!Objects.equals(last.get(e.getKey()), e.getValue())) {
                    record(sheetId, t.name(), e.getKey(), today, e.getValue());
                }
            }
            for (Map.Entry<String, String> e : last.entrySet()) {
                if (e.getValue() != null && !now.containsKey(e.getKey())) {
                    record(sheetId, t.name(), e.getKey(), today, null);
                }
            }
        }
    }

    /** The id of the last version recorded for the sheet (0: none), which changes whenever a capture records one. */
    public long lastRecorded(String sheetId) {
        Long id = jdbc.queryForObject("SELECT MAX(id) FROM row_history WHERE sheet_id = ?", Long.class, sheetId);
        return id == null ? 0 : id;
    }

    /** Every version recorded for the tracked table, oldest first. */
    public List<List<String>> versions(String sheetId, String table) {
        return jdbc.query("SELECT data FROM row_history WHERE sheet_id = ? AND tbl = ? AND data IS NOT NULL ORDER BY id",
                (rs, n) -> {
                    List<String> values = new ArrayList<>();
                    for (String v : rs.getString(1).split(String.valueOf(SEP), -1)) {
                        values.add(NULL.equals(v) ? null : v);
                    }
                    return values;
                }, sheetId, table);
    }

    private void record(String sheetId, String table, String key, LocalDate on, String data) {
        jdbc.update("INSERT INTO row_history (sheet_id, tbl, row_key, changed_on, data) VALUES (?, ?, ?, ?, ?)",
                sheetId, table, key, on, data);
    }

    /** The tracked table's rows as they stood at the end of {@code date}, each as its column values. */
    public List<List<String>> rows(String sheetId, String table, LocalDate date) {
        return jdbc.query("SELECT h.data FROM row_history h WHERE h.sheet_id = ? AND h.tbl = ? AND h.id ="
                + " (SELECT MAX(x.id) FROM row_history x WHERE x.sheet_id = h.sheet_id AND x.tbl = h.tbl"
                + " AND x.row_key = h.row_key AND x.changed_on <= ?) AND h.data IS NOT NULL ORDER BY h.id",
                (rs, n) -> {
                    List<String> values = new ArrayList<>();
                    for (String v : rs.getString(1).split(String.valueOf(SEP), -1)) {
                        values.add(NULL.equals(v) ? null : v);
                    }
                    return values;
                }, sheetId, table, date);
    }

    private static LocalDate date(String v) {
        return v == null ? null : LocalDate.parse(v);
    }

    private static BigDecimal decimal(String v) {
        return v == null ? null : new BigDecimal(v);
    }

    /**
     * The sheet as it stood at the end of a date: its people (by id) with their grades and holds, their claims, the
     * rates and the settings; with {@code date} standing in for the sheet's today.
     */
    public record Past(LocalDate date, Map<Long, Person> people, List<Claim> claims, List<Rate> rates,
            Map<String, NavigableMap<LocalDate, String>> dated, Map<String, String> settings) {

        /** The person's claims then. */
        public List<Claim> claimsOf(long personId) {
            return claims.stream().filter(c -> c.personId() == personId).toList();
        }

        /** The grade's rate in force on a date then. */
        public Rate rateOn(String grade, LocalDate on) {
            if (on == null) {
                return null;
            }
            Optional<Rate> rate = rates.stream()
                    .filter(r -> r.grade().equals(grade) && (r.from() == null || !r.from().isAfter(on)))
                    .max(Comparator.comparing(Rate::from, Comparator.nullsFirst(Comparator.naturalOrder())));
            return rate.filter(r -> r.appliesThrough(on)).orElse(null);
        }

        private NavigableMap<LocalDate, String> history(String key) {
            return dated.getOrDefault(key, new TreeMap<>());
        }

        /** The floor by date then. */
        public Function<LocalDate, BigDecimal> floor() {
            NavigableMap<LocalDate, String> h = history(SettingsRepository.FLOOR);
            return on -> new BigDecimal(SettingsRepository.on(h, on).orElse(SettingsRepository.DEFAULT_FLOOR));
        }

        /** The cap in force on a date (null: none). */
        public BigDecimal capOn(LocalDate on) {
            return SettingsRepository.on(history(SettingsRepository.CAP), on).map(BigDecimal::new).orElse(null);
        }

        /** What makes the late charge with the date standing in for the sheet's today. */
        public Dues.Late late() {
            NavigableMap<LocalDate, String> h = history(SettingsRepository.LATE_PCT);
            NavigableMap<LocalDate, String> modes = history(SettingsRepository.ROUNDING);
            String policy = settings.get(SettingsRepository.POLICY_DATE);
            return new Dues.Late(date,
                    on -> new BigDecimal(SettingsRepository.on(h, on).orElse(SettingsRepository.DEFAULT_LATE_PCT)),
                    policy == null || policy.isEmpty() ? date : LocalDate.parse(policy),
                    c -> {
                        Person p = people.get(c.personId());
                        if (p == null) return 0;
                        return SettingsRepository.on(history(SettingsRepository.graceKey(p.gradeOn(c.date()))), c.date())
                                .map(Integer::parseInt).orElse(0);
                    },
                    on -> SettingsRepository.roundingMode(SettingsRepository.on(modes, on).orElse(null)));
        }
    }

    /** Rebuild the sheet as it stood at the end of {@code date} from its recorded history. */
    public Past asOf(String sheetId, LocalDate date) {
        Map<Long, List<GradeFrom>> grades = new HashMap<>();
        for (List<String> r : rows(sheetId, "person_grade", date)) {
            grades.computeIfAbsent(Long.parseLong(r.get(0)), k -> new ArrayList<>()).add(new GradeFrom(r.get(2), date(r.get(1))));
        }
        Map<Long, List<HoldSpan>> holds = new HashMap<>();
        for (List<String> r : rows(sheetId, "person_hold", date)) {
            holds.computeIfAbsent(Long.parseLong(r.get(1)), k -> new ArrayList<>()).add(new HoldSpan(date(r.get(2)), date(r.get(3))));
        }
        Map<Long, Person> people = new LinkedHashMap<>();
        for (List<String> r : rows(sheetId, "person", date)) {
            long id = Long.parseLong(r.get(0));
            List<GradeFrom> theirs = grades.getOrDefault(id, List.of());
            Person shell = new Person(id, sheetId, r.get(1), r.get(2), 0, 0, null, null, date(r.get(3)),
                    holds.getOrDefault(id, List.of()), List.of(), theirs, r.get(4) == null ? null : Integer.valueOf(r.get(4)), null);
            people.put(id, new Person(id, sheetId, r.get(1), shell.gradeOn(date), 0, 0, null, null, date(r.get(3)),
                    holds.getOrDefault(id, List.of()), List.of(), theirs, shell.terms(), null));
        }
        List<List<String>> claimRows = rows(sheetId, "claim", date);
        List<Claim> claims = new ArrayList<>();
        for (List<String> r : claimRows) {
            long personId = Long.parseLong(r.get(1));
            LocalDate claimDate = date(r.get(3));
            String corrects = r.get(10);
            LocalDate roundDate = claimDate;
            if (corrects != null) {
                for (List<String> k : claimRows) {
                    if (Long.parseLong(k.get(1)) == personId && corrects.equals(k.get(6))) {
                        roundDate = date(k.get(3));
                    }
                }
            }
            ClaimStatus status = ClaimStatus.valueOf(r.get(5));
            LocalDate deferredUntil = date(r.get(12));
            boolean deferred = (status == ClaimStatus.OPEN || status == ClaimStatus.SETTLED)
                    && !Boolean.parseBoolean(r.get(8)) && deferredUntil != null && deferredUntil.isAfter(date);
            claims.add(new Claim(Long.parseLong(r.get(0)), sheetId, personId, decimal(r.get(2)).setScale(2), claimDate,
                    r.get(4), status, r.get(6), decimal(r.get(7)), null, Boolean.parseBoolean(r.get(8)), decimal(r.get(9)),
                    corrects, roundDate, 0, date(r.get(11)), List.of(), deferredUntil, deferred, 0, null, null, false, null, null, null,
                    null, List.of(), null, List.of(), r.size() > 13 && Boolean.parseBoolean(r.get(13)), 0,
                    r.size() > 14 && Boolean.parseBoolean(r.get(14))));
        }
        List<Rate> rates = new ArrayList<>();
        for (List<String> r : rows(sheetId, "rate", date)) {
            rates.add(new Rate(sheetId, r.get(0), decimal(r.get(2)).setScale(2), date(r.get(1)), date(r.get(3))));
        }
        Map<String, NavigableMap<LocalDate, String>> dated = new HashMap<>();
        for (List<String> r : rows(sheetId, "setting_dated", date)) {
            dated.computeIfAbsent(r.get(0), k -> new TreeMap<>()).put(date(r.get(1)), r.get(2) == null ? "" : r.get(2));
        }
        Map<String, String> settings = new HashMap<>();
        for (List<String> r : rows(sheetId, "setting", date)) {
            settings.put(r.get(0), r.get(1));
        }
        return new Past(date, people, claims, rates, dated, settings);
    }
}
