package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Keeps each merge made on a sheet with what the merged person brought (see V106), so the last merge
 * into a person can be undone: the merged person is put back with the claims that came from them, their
 * own aliases, statements and the rows removed with them. Patron, pool, crew and period-figure changes stay.
 */
@Repository
public class MergeLogRepository {

    /** Rows removed with the merged person (keyed by person_id) that come back with them. */
    private static final List<String> TABLES = List.of("person_grade", "person_terms", "person_hold",
            "person_watch", "person_snapshot", "person_retirement", "claim_share");

    private final JdbcTemplate jdbc;

    public MergeLogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A merge made on a sheet. */
    public record Merge(long id, long fromId, long intoId, String fromName, LocalDate on, String by,
            int statements, boolean undone) {
    }

    /**
     * Record a merge about to be made (call before {@link PersonRepository#merge}): what the merged person
     * has now. Returns the merge's id, for {@link #merged} once it is made.
     */
    public long record(String sheetId, long fromId, long intoId, String fromName, LocalDate on, String by) {
        Integer count = jdbc.queryForObject("SELECT statement_count FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, fromId, sheetId);
        jdbc.update("INSERT INTO person_merge (sheet_id, from_id, into_id, from_name, merged_on, merged_by, statements)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", sheetId, fromId, intoId, fromName, java.sql.Date.valueOf(on), by,
                count == null ? 0 : count);
        long mergeId = jdbc.queryForObject("SELECT MAX(id) FROM person_merge WHERE sheet_id = ?", Long.class, sheetId);
        for (Long claimId : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?",
                Long.class, sheetId, fromId))
            jdbc.update("INSERT INTO person_merge_claim (merge_id, claim_id) VALUES (?, ?)", mergeId, claimId);
        for (Long aliasId : jdbc.queryForList("SELECT id FROM person_alias WHERE sheet_id = ? AND person_id = ?",
                Long.class, sheetId, fromId))
            jdbc.update("INSERT INTO person_merge_alias (merge_id, alias_id, own) VALUES (?, ?, TRUE)", mergeId, aliasId);
        keep(mergeId, "person", jdbc.queryForList("SELECT * FROM person WHERE id = ? AND sheet_id = ?", fromId, sheetId));
        for (String table : TABLES)
            keep(mergeId, table, jdbc.queryForList("SELECT * FROM " + table + " WHERE sheet_id = ? AND person_id = ?",
                    sheetId, fromId));
        return mergeId;
    }

    /** Once the merge is made: note the alias the merged person's name became on the other. */
    public void merged(String sheetId, long mergeId, long intoId, String fromName) {
        Long aliasId = jdbc.queryForObject("SELECT MAX(id) FROM person_alias WHERE sheet_id = ? AND person_id = ?"
                + " AND alias = ?", Long.class, sheetId, intoId, fromName);
        if (aliasId != null)
            jdbc.update("INSERT INTO person_merge_alias (merge_id, alias_id, own) VALUES (?, ?, FALSE)", mergeId, aliasId);
    }

    /** The last merge made into the person on the sheet (undone or not), or null: none. */
    public Merge last(String sheetId, long intoId) {
        List<Merge> found = jdbc.query("SELECT id, from_id, into_id, from_name, merged_on, merged_by, statements, undone"
                + " FROM person_merge WHERE sheet_id = ? AND into_id = ? ORDER BY id DESC LIMIT 1",
                (rs, n) -> new Merge(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4),
                        rs.getDate(5).toLocalDate(), rs.getString(6), rs.getInt(7), rs.getBoolean(8)),
                sheetId, intoId);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Undo the merge: the merged person is back at the end of the sheet's list (their id, name, grade and
     * the rest as they were), with the claims that came from them and are still the other's (as they are
     * now), their own aliases (the alias their name became is removed from the other), their statements
     * (the other's count drops by theirs), and their grades, terms, holds, watchers, snapshots and shares.
     */
    public void undo(String sheetId, Merge merge) {
        long fromId = merge.fromId();
        long intoId = merge.intoId();
        // The person, at the end of the list.
        for (Map<String, String> row : rows(merge.id(), "person")) {
            Map<String, String> values = new LinkedHashMap<>(row);
            values.remove("POSITION");
            List<String> cols = new ArrayList<>(values.keySet());
            List<Object> args = new ArrayList<>(values.values());
            StringBuilder sql = new StringBuilder("INSERT INTO person (");
            for (String c : cols) sql.append('"').append(c).append("\", ");
            sql.append("POSITION) VALUES (");
            sql.append("?, ".repeat(cols.size()));
            sql.append("(SELECT COALESCE(MAX(o.position), 0) + 1 FROM person o WHERE o.sheet_id = ?))");
            args.add(sheetId);
            jdbc.update(sql.toString(), args.toArray());
        }
        // The rows removed with them (each takes a new id).
        for (String table : TABLES) {
            Set<String> identity = identityColumns(table);
            for (Map<String, String> row : rows(merge.id(), table)) {
                if (row.containsKey("CLAIM_ID")) {
                    Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE id = ? AND sheet_id = ?",
                            Integer.class, Long.parseLong(row.get("CLAIM_ID")), sheetId);
                    if (n == null || n == 0) continue;
                }
                List<String> cols = new ArrayList<>();
                List<Object> args = new ArrayList<>();
                for (Map.Entry<String, String> e : row.entrySet()) {
                    if (identity.contains(e.getKey())) continue;
                    cols.add('"' + e.getKey() + '"');
                    args.add(e.getValue());
                }
                jdbc.update("INSERT INTO " + table + " (" + String.join(", ", cols) + ") VALUES ("
                        + String.join(", ", java.util.Collections.nCopies(cols.size(), "?")) + ")", args.toArray());
            }
        }
        // The claims that came from them, as they are now.
        jdbc.update("UPDATE claim SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND id IN"
                + " (SELECT claim_id FROM person_merge_claim WHERE merge_id = ?)", fromId, sheetId, intoId, merge.id());
        // Their own aliases leave the other's; the alias their name became goes.
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND id IN"
                + " (SELECT alias_id FROM person_merge_alias WHERE merge_id = ? AND own)", fromId, sheetId, intoId,
                merge.id());
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ? AND id IN"
                + " (SELECT alias_id FROM person_merge_alias WHERE merge_id = ? AND NOT own)", sheetId, intoId,
                merge.id());
        // Their statements (the first of the other's) come back; the other's own move down past them.
        int fc = merge.statements();
        if (fc > 0) {
            jdbc.update("UPDATE statement SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND seq <= ?",
                    fromId, sheetId, intoId, fc);
            jdbc.update("UPDATE statement SET seq = -(seq - ?) WHERE sheet_id = ? AND person_id = ?", fc, sheetId, intoId);
            jdbc.update("UPDATE statement SET seq = -seq WHERE sheet_id = ? AND person_id = ? AND seq < 0", sheetId, intoId);
            jdbc.update("UPDATE person SET statement_count = GREATEST(statement_count - ?, 0) WHERE id = ? AND sheet_id = ?",
                    fc, intoId, sheetId);
            jdbc.update("UPDATE person SET stated_total = NULL, statement_date = NULL"
                    + " WHERE id = ? AND sheet_id = ? AND statement_count = 0", intoId, sheetId);
        }
        jdbc.update("UPDATE person_merge SET undone = TRUE WHERE id = ?", merge.id());
    }

    private void keep(long mergeId, String table, List<Map<String, Object>> rows) {
        int rowNo = 0;
        for (Map<String, Object> row : rows) {
            rowNo++;
            for (Map.Entry<String, Object> e : row.entrySet()) {
                Object v = e.getValue();
                String text = v == null ? null : v instanceof BigDecimal b ? b.toPlainString() : v.toString();
                jdbc.update("INSERT INTO person_merge_row (merge_id, table_name, row_no, column_name, column_value)"
                        + " VALUES (?, ?, ?, ?, ?)", mergeId, table, rowNo, e.getKey(), text);
            }
        }
    }

    private List<Map<String, String>> rows(long mergeId, String table) {
        Map<Integer, Map<String, String>> byRow = new LinkedHashMap<>();
        jdbc.query("SELECT row_no, column_name, column_value FROM person_merge_row WHERE merge_id = ? AND table_name = ?"
                + " ORDER BY row_no, id", rs -> {
                    byRow.computeIfAbsent(rs.getInt(1), k -> new LinkedHashMap<>()).put(rs.getString(2), rs.getString(3));
                }, mergeId, table);
        return new ArrayList<>(byRow.values());
    }

    private Set<String> identityColumns(String table) {
        return new HashSet<>(jdbc.queryForList("SELECT column_name FROM information_schema.columns"
                + " WHERE table_schema = 'PUBLIC' AND LOWER(table_name) = ? AND is_identity = 'YES'",
                String.class, table.toLowerCase()));
    }
}
