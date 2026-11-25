package net.officefloor.hq.app.statement;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists the statements taken of each person on a sheet. */
@Repository
public class StatementStore {

    private final JdbcTemplate jdbc;

    public StatementStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String SUMMARY = "SELECT s.person_id, COUNT(*) AS n,"
            + " (SELECT l.due_total FROM statement l WHERE l.sheet_id = s.sheet_id AND l.person_id = s.person_id"
            + " ORDER BY l.id DESC FETCH FIRST 1 ROW ONLY) AS due_total,"
            + " (SELECT l.taken_on FROM statement l WHERE l.sheet_id = s.sheet_id AND l.person_id = s.person_id"
            + " ORDER BY l.id DESC FETCH FIRST 1 ROW ONLY) AS taken_on"
            + " FROM statement s WHERE s.sheet_id = ?";

    private static StatementSummary row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new StatementSummary(rs.getLong("person_id"), rs.getLong("n"), rs.getString("due_total"),
                rs.getDate("taken_on").toLocalDate().toString(), List.of());
    }

    private static final String LINES = "SELECT person_id, taken_on, due_total FROM statement WHERE sheet_id = ?";

    /** Each person's statements, oldest first (by date, then in the order they were taken). */
    private java.util.Map<Long, List<StatementSummary.Line>> lines(String sql, Object... args) {
        java.util.Map<Long, List<StatementSummary.Line>> by = new java.util.HashMap<>();
        jdbc.query(sql + " ORDER BY taken_on, id", rs -> {
            by.computeIfAbsent(rs.getLong("person_id"), k -> new java.util.ArrayList<>())
                    .add(new StatementSummary.Line(rs.getDate("taken_on").toLocalDate().toString(),
                            rs.getString("due_total")));
        }, args);
        return by;
    }

    private static StatementSummary withLines(StatementSummary s, java.util.Map<Long, List<StatementSummary.Line>> by) {
        return new StatementSummary(s.personId(), s.count(), s.dueTotal(), s.date(),
                by.getOrDefault(s.personId(), List.of()));
    }

    /** The summary of every person on the sheet who has had a statement taken. */
    public List<StatementSummary> list(String sheetId) {
        java.util.Map<Long, List<StatementSummary.Line>> by = lines(LINES, sheetId);
        return jdbc.query(SUMMARY + " GROUP BY s.sheet_id, s.person_id", StatementStore::row, sheetId).stream()
                .map(s -> withLines(s, by)).toList();
    }

    /** The person's summary (count 0 when none was taken). */
    public StatementSummary of(String sheetId, long personId) {
        List<StatementSummary> found = jdbc.query(SUMMARY + " AND s.person_id = ? GROUP BY s.sheet_id, s.person_id",
                StatementStore::row, sheetId, personId);
        if (found.isEmpty()) return new StatementSummary(personId, 0, null, null, List.of());
        return withLines(found.get(0), lines(LINES + " AND person_id = ?", sheetId, personId));
    }

    public void add(String sheetId, long personId, String dueTotal, int claims, LocalDate today, String user) {
        jdbc.update("INSERT INTO statement (sheet_id, person_id, due_total, claims, taken_on, taken_by)"
                + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, personId, dueTotal, claims, Date.valueOf(today), user);
    }

    /** The due-total of the person's last statement; null when none was taken. */
    public String lastDueTotal(String sheetId, long personId) {
        List<String> found = jdbc.queryForList("SELECT due_total FROM statement WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY id DESC FETCH FIRST 1 ROW ONLY", String.class, sheetId, personId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Remove the person's last statement (none removed when none was taken). */
    public void removeLast(String sheetId, long personId) {
        jdbc.update("DELETE FROM statement WHERE id = (SELECT MAX(id) FROM statement WHERE sheet_id = ? AND person_id = ?)",
                sheetId, personId);
    }
}
