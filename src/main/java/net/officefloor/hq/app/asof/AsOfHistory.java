package net.officefloor.hq.app.asof;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The sheet as it stood at the end of a date (the as-of view of one user's screen): every change made while
 * the sheet's today was on or before that date counts, every later change does not, and the date stands in
 * for the sheet's today.
 *
 * <p>Before each change, when the sheet's today differs from the today it was last changed on, everything
 * stored for the sheet (every table carrying a sheet id, and the sheet's own row) is kept as a snapshot
 * labelled with that last-changed today. A view of a date reads the latest snapshot labelled on or before it
 * (or the sheet as stored now, when last changed on or before it), puts it in place of the sheet's rows in a
 * transaction, sets the sheet's today to the date, runs the ordinary read, and rolls everything back — so
 * every figure is worked out exactly as it is for the live sheet, and nothing is written. The sheet's parent
 * sheets (whose rates fill in where it has none) are put in place as they stood at the end of the date too;
 * the parent itself is kept on the sheet's own row outside the snapshots, so a view still shows it.
 */
@Service
public class AsOfHistory {

    /** The header the front end sends while its screen shows the sheet as of a date (yyyy-mm-dd). */
    public static final String HEADER = "X-As-Of";

    /**
     * The header the front end sends on its reads while its screen previews the sheet as if its today were a
     * date (yyyy-mm-dd): the sheet's current records, with that date standing in for its today. Changes never
     * carry it, so they always use the sheet's real today.
     */
    public static final String PREVIEW_HEADER = "X-Preview";

    /** The label of the snapshot of a sheet before its first change. */
    private static final LocalDate START = LocalDate.of(1, 1, 1);

    /** Columns of the sheet's own row that are not part of what it holds. */
    private static final Set<String> SHEET_KEPT = Set.of("ID", "TODAY", "CHANGED_ON", "PARENT");

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;
    private final TransactionTemplate tx;
    private final Map<String, ReentrantLock> locks = new ConcurrentHashMap<>();
    private volatile List<String> tables;

    public AsOfHistory(JdbcTemplate jdbc, SheetStore sheets, PlatformTransactionManager txManager) {
        this.jdbc = jdbc;
        this.sheets = sheets;
        this.tx = new TransactionTemplate(txManager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** The as-of date the header asks for; null when none. */
    public static LocalDate parse(String header) throws InvalidSheetRequestException {
        if (header == null || header.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(header.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter the as-of date as yyyy-mm-dd.");
        }
    }

    /**
     * Read the sheet as it stood at the end of the as-of header's date; else, with a preview date, its current
     * records as if its today were that date (worked out in a transaction rolled back, so nothing a change of
     * today does happens and nothing is written); as it is now when there is neither.
     */
    public <T> T read(String sheetId, String header, String previewHeader, Supplier<T> reader)
            throws InvalidSheetRequestException {
        if (parse(header) == null) {
            LocalDate preview = parsePreview(previewHeader);
            if (preview != null) {
                return readTreePreview(sheetId, List.of(), preview, reader);
            }
        }
        return read(sheetId, header, reader);
    }

    /** Read a tree of sheets as {@link #readTree}; with only a preview date, each with that date as its today. */
    public <T> T readTree(String sheetId, java.util.Collection<String> others, String header, String previewHeader,
            Supplier<T> reader) throws InvalidSheetRequestException {
        if (parse(header) == null) {
            LocalDate preview = parsePreview(previewHeader);
            if (preview != null) {
                return readTreePreview(sheetId, others, preview, reader);
            }
        }
        return readTree(sheetId, others, header, reader);
    }

    /** The preview date the header asks for; null when none. */
    public static LocalDate parsePreview(String header) throws InvalidSheetRequestException {
        if (header == null || header.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(header.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter the preview date as yyyy-mm-dd.");
        }
    }

    private <T> T readTreePreview(String sheetId, java.util.Collection<String> others, LocalDate preview,
            Supplier<T> reader) {
        sheets.today(sheetId);
        Set<String> all = new java.util.TreeSet<>();
        all.add(sheetId);
        all.addAll(others);
        List<ReentrantLock> held = new ArrayList<>();
        try {
            for (String id : all) {
                ReentrantLock lock = locks.computeIfAbsent(id, k -> new ReentrantLock());
                lock.lock();
                held.add(lock);
            }
            return tx.execute(status -> {
                status.setRollbackOnly();
                for (String id : all) {
                    if (id.equals(sheetId) || sheets.exists(id)) {
                        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(preview), id);
                    }
                }
                return reader.get();
            });
        } finally {
            for (int i = held.size() - 1; i >= 0; i--) {
                held.get(i).unlock();
            }
        }
    }

    /** Read the sheet as it stood at the end of the header's date; as it is now when there is none. */
    public <T> T read(String sheetId, String header, Supplier<T> reader) throws InvalidSheetRequestException {
        LocalDate asOf = parse(header);
        if (asOf == null) {
            return reader.get();
        }
        sheets.today(sheetId); // the sheet exists (created, and kept, on first use)
        ReentrantLock lock = locks.computeIfAbsent(sheetId, k -> new ReentrantLock());
        lock.lock();
        try {
            return tx.execute(status -> {
                status.setRollbackOnly();
                // the parent sheets whose rates fill in are shown as they stood at the end of that date too
                List<String> lineage = net.officefloor.hq.app.settings.SettingsStore.rateLineage(jdbc, sheetId,
                        net.officefloor.hq.app.rate.RateStore.PARENT_LEVELS);
                for (String id : lineage) {
                    if (id.equals(sheetId) || sheets.exists(id)) {
                        put(id, asOf);
                    }
                }
                return reader.get();
            });
        } finally {
            lock.unlock();
        }
    }

    /**
     * Read a tree of sheets (the sheet and the given others, e.g. its descendants) each as it stood at the end of
     * the header's date, with that date as each one's today; as they are now when there is none. The parents of
     * every one of them (whose rates fill in) are put in place as they stood too.
     */
    public <T> T readTree(String sheetId, java.util.Collection<String> others, String header, Supplier<T> reader)
            throws InvalidSheetRequestException {
        LocalDate asOf = parse(header);
        if (asOf == null) {
            return reader.get();
        }
        sheets.today(sheetId);
        Set<String> all = new java.util.TreeSet<>();
        all.add(sheetId);
        all.addAll(others);
        for (String id : List.copyOf(all)) {
            for (String up : net.officefloor.hq.app.settings.SettingsStore.rateLineage(jdbc, id,
                    net.officefloor.hq.app.rate.RateStore.PARENT_LEVELS)) {
                if (up.equals(sheetId) || sheets.exists(up)) {
                    all.add(up);
                }
            }
        }
        // locked in one order so two tree reads at once cannot wait on each other
        List<ReentrantLock> held = new ArrayList<>();
        try {
            for (String id : all) {
                ReentrantLock lock = locks.computeIfAbsent(id, k -> new ReentrantLock());
                lock.lock();
                held.add(lock);
            }
            return tx.execute(status -> {
                status.setRollbackOnly();
                for (String id : all) {
                    if (id.equals(sheetId) || sheets.exists(id)) {
                        put(id, asOf);
                    }
                }
                return reader.get();
            });
        } finally {
            for (int i = held.size() - 1; i >= 0; i--) {
                held.get(i).unlock();
            }
        }
    }

    /** About to change the sheet: keep what it holds, when its today moved on since its last change. */
    public synchronized void beforeChange(String sheetId) {
        LocalDate today = sheets.today(sheetId);
        LocalDate changedOn = jdbc.queryForObject("SELECT changed_on FROM sheet WHERE id = ?",
                (rs, i) -> {
                    Date d = rs.getDate(1);
                    return d == null ? null : d.toLocalDate();
                }, sheetId);
        if (changedOn != null && changedOn.equals(today)) {
            return;
        }
        LocalDate label = changedOn == null ? START : changedOn;
        jdbc.update("INSERT INTO asof_snapshot (sheet_id, label, data) VALUES (?, ?, ?)", sheetId,
                Date.valueOf(label), serialize(capture(sheetId)));
        jdbc.update("UPDATE sheet SET changed_on = ? WHERE id = ?", Date.valueOf(today), sheetId);
    }

    // ---- snapshots ------------------------------------------------------------------------------

    /** Everything stored for the sheet: each table's rows, and (under "SHEET") its own row's held columns. */
    private HashMap<String, ArrayList<HashMap<String, Object>>> capture(String sheetId) {
        HashMap<String, ArrayList<HashMap<String, Object>>> data = new HashMap<>();
        for (String table : tables()) {
            ArrayList<HashMap<String, Object>> rows = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList("SELECT * FROM " + table + " WHERE sheet_id = ?", sheetId)) {
                rows.add(new HashMap<>(row));
            }
            data.put(table, rows);
        }
        ArrayList<HashMap<String, Object>> sheetRow = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT * FROM sheet WHERE id = ?", sheetId)) {
            HashMap<String, Object> held = new HashMap<>();
            row.forEach((k, v) -> {
                if (!SHEET_KEPT.contains(k.toUpperCase())) held.put(k.toUpperCase(), v);
            });
            sheetRow.add(held);
        }
        data.put("SHEET", sheetRow);
        return data;
    }

    /** Put the sheet as it stood at the end of asOf in place of its rows (inside a transaction rolled back). */
    private void put(String sheetId, LocalDate asOf) {
        Date changed = jdbc.queryForObject("SELECT changed_on FROM sheet WHERE id = ?", Date.class, sheetId);
        boolean now = changed != null && !changed.toLocalDate().isAfter(asOf);
        if (!now) {
            List<byte[]> found = jdbc.query("SELECT data FROM asof_snapshot WHERE sheet_id = ? AND label <= ? "
                    + "ORDER BY id DESC FETCH FIRST 1 ROWS ONLY", (rs, i) -> rs.getBytes(1), sheetId, Date.valueOf(asOf));
            Map<String, ArrayList<HashMap<String, Object>>> data = found.isEmpty() ? Map.of() : deserialize(found.get(0));
            List<String> order = tables();
            for (int i = order.size() - 1; i >= 0; i--) {
                jdbc.update("DELETE FROM " + order.get(i) + " WHERE sheet_id = ?", sheetId);
            }
            for (String table : order) {
                for (HashMap<String, Object> row : data.getOrDefault(table, new ArrayList<>())) {
                    insert(table, row);
                }
            }
            List<HashMap<String, Object>> sheetRow = data.getOrDefault("SHEET", new ArrayList<>());
            if (!sheetRow.isEmpty()) {
                update(sheetId, sheetRow.get(0));
            } else {
                jdbc.update("UPDATE sheet SET archived = FALSE, last_claim_number = 0, last_batch = 0 WHERE id = ?", sheetId);
            }
        }
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(asOf), sheetId);
    }

    private void insert(String table, Map<String, Object> row) {
        Set<String> columns = columns(table);
        List<String> names = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        row.forEach((k, v) -> {
            if (columns.contains(k.toUpperCase())) {
                names.add(k);
                values.add(v);
            }
        });
        if (names.isEmpty()) return;
        jdbc.update("INSERT INTO " + table + " (" + String.join(", ", names) + ") VALUES ("
                + String.join(", ", names.stream().map(n -> "?").toList()) + ")", values.toArray());
    }

    private void update(String sheetId, Map<String, Object> held) {
        Set<String> columns = columns("SHEET");
        List<String> sets = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        held.forEach((k, v) -> {
            if (columns.contains(k) && !SHEET_KEPT.contains(k)) {
                sets.add(k + " = ?");
                values.add(v);
            }
        });
        if (sets.isEmpty()) return;
        values.add(sheetId);
        jdbc.update("UPDATE sheet SET " + String.join(", ", sets) + " WHERE id = ?", values.toArray());
    }

    // ---- schema ---------------------------------------------------------------------------------

    private final Map<String, Set<String>> columnsByTable = new ConcurrentHashMap<>();

    private Set<String> columns(String table) {
        return columnsByTable.computeIfAbsent(table, t -> new LinkedHashSet<>(jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'PUBLIC' AND table_name = ?",
                String.class, t)));
    }

    /** Every table holding a sheet's rows (by its sheet_id column), each after the tables it refers to. */
    private List<String> tables() {
        List<String> found = tables;
        if (found != null) return found;
        List<String> all = jdbc.queryForList("SELECT table_name FROM information_schema.columns "
                + "WHERE table_schema = 'PUBLIC' AND column_name = 'SHEET_ID' AND table_name <> 'SHEET' "
                + "AND table_name NOT LIKE 'ASOF\\_%' ESCAPE '\\' ORDER BY table_name", String.class);
        Map<String, Set<String>> refersTo = jdbc.execute((ConnectionCallback<Map<String, Set<String>>>) con -> {
            DatabaseMetaData meta = con.getMetaData();
            Map<String, Set<String>> refs = new HashMap<>();
            for (String t : all) {
                Set<String> to = new LinkedHashSet<>();
                try (ResultSet rs = meta.getImportedKeys(null, "PUBLIC", t)) {
                    while (rs.next()) to.add(rs.getString("PKTABLE_NAME").toUpperCase());
                }
                refs.put(t, to);
            }
            return refs;
        });
        List<String> ordered = new ArrayList<>();
        Set<String> placed = new LinkedHashSet<>();
        for (String t : all) place(t, all, refersTo, ordered, placed);
        tables = List.copyOf(ordered);
        return tables;
    }

    private static void place(String t, List<String> all, Map<String, Set<String>> refersTo, List<String> ordered,
            Set<String> placed) {
        if (!placed.add(t)) return;
        for (String to : refersTo.getOrDefault(t, Set.of())) {
            if (all.contains(to)) place(to, all, refersTo, ordered, placed);
        }
        ordered.add(t);
    }

    // ---- storage --------------------------------------------------------------------------------

    private static byte[] serialize(HashMap<String, ArrayList<HashMap<String, Object>>> data) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(data);
        } catch (IOException e) {
            throw new IllegalStateException("Could not keep the sheet's history", e);
        }
        return bytes.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, ArrayList<HashMap<String, Object>>> deserialize(byte[] data) {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(data))) {
            return (Map<String, ArrayList<HashMap<String, Object>>>) in.readObject();
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException("Could not read the sheet's history", e);
        }
    }
}
