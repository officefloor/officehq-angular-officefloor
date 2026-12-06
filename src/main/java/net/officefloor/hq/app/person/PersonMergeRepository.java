package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Keeps each merge of a person into another, so the steward who made it can undo it on the same sheet-today: the
 * merged person's row, dated grades and terms, the claims and own aliases that went to the other, and the alias their
 * name became.
 */
@Repository
public class PersonMergeRepository {

    /** The last merge into a person on a sheet. */
    public record Merge(long id, String sheetId, long fromId, long intoId, String byUser, LocalDate madeOn,
            Long nameAliasId, boolean undone) {
    }

    private final JdbcTemplate jdbc;

    public PersonMergeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The stored columns of a person, as the kept row has them. */
    private String columns() {
        List<String> names = jdbc.queryForList("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS"
                + " WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = 'PERSON_MERGE_PERSON' AND COLUMN_NAME <> 'MERGE_ID'"
                + " ORDER BY ORDINAL_POSITION", String.class);
        return String.join(", ", names);
    }

    /**
     * Keeps what a merge about to be made needs to be undone (before anything moves): the person's row, dated grades
     * and terms, their claims (with their list order) and own aliases. Returns the merge's id.
     */
    public long keep(Person from, Person into, String user, LocalDate today) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(c -> {
            PreparedStatement ps = c.prepareStatement("INSERT INTO person_merge (sheet_id, from_id, into_id, by_user,"
                    + " made_on) VALUES (?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, from.sheetId());
            ps.setLong(2, from.id());
            ps.setLong(3, into.id());
            ps.setString(4, user);
            ps.setObject(5, today == null ? null : java.sql.Date.valueOf(today));
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        String cols = columns();
        jdbc.update("INSERT INTO person_merge_person (" + cols + ", merge_id) SELECT " + cols + ", ? FROM person"
                + " WHERE id = ?", id, from.id());
        jdbc.update("INSERT INTO person_merge_claim (merge_id, claim_id, list_order) SELECT ?, id, list_order"
                + " FROM claim WHERE sheet_id = ? AND person_id = ?", id, from.sheetId(), from.id());
        jdbc.update("INSERT INTO person_merge_alias (merge_id, alias_id) SELECT ?, id FROM person_alias"
                + " WHERE person_id = ?", id, from.id());
        jdbc.update("INSERT INTO person_merge_grade (merge_id, from_date, grade) SELECT ?, from_date, grade"
                + " FROM person_grade WHERE person_id = ?", id, from.id());
        jdbc.update("INSERT INTO person_merge_terms (merge_id, from_date, days) SELECT ?, from_date, days"
                + " FROM person_terms WHERE person_id = ?", id, from.id());
        return id;
    }

    /** Notes the alias the merged person's name became, once the merge is made. */
    public void noteNameAlias(long mergeId, String sheetId, long intoId, String name) {
        List<Long> found = jdbc.queryForList("SELECT id FROM person_alias WHERE sheet_id = ? AND person_id = ?"
                + " AND alias = ? ORDER BY id DESC", Long.class, sheetId, intoId, name);
        if (!found.isEmpty()) {
            jdbc.update("UPDATE person_merge SET name_alias_id = ? WHERE id = ?", found.get(0), mergeId);
        }
    }

    /** The last merge into the person on the sheet, or null when none was ever made. */
    public Merge last(String sheetId, long intoId) {
        List<Merge> found = jdbc.query("SELECT id, sheet_id, from_id, into_id, by_user, made_on, name_alias_id, undone"
                + " FROM person_merge WHERE sheet_id = ? AND into_id = ? ORDER BY id DESC LIMIT 1",
                (rs, i) -> new Merge(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getLong(4), rs.getString(5),
                        rs.getDate(6) == null ? null : rs.getDate(6).toLocalDate(),
                        rs.getObject(7, Long.class), rs.getBoolean(8)),
                sheetId, intoId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The merged person's name as kept, or null. */
    public String keptName(long mergeId) {
        List<String> found = jdbc.queryForList("SELECT name FROM person_merge_person WHERE merge_id = ?",
                String.class, mergeId);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Whether the merged name is now some person's name on the sheet, or an alias there other than the one the merge
     * made of it (ignoring case and surrounding spaces).
     */
    public boolean nameTaken(Merge merge, String name) {
        Integer people = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ?"
                + " AND name_key = LOWER(TRIM(?))", Integer.class, merge.sheetId(), name);
        Integer aliases = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ?"
                + " AND alias_key = LOWER(TRIM(?)) AND id <> ?", Integer.class, merge.sheetId(), name,
                merge.nameAliasId() == null ? -1L : merge.nameAliasId());
        return (people != null && people > 0) || (aliases != null && aliases > 0);
    }

    /** Whether a person's id is in use on any sheet now. */
    public boolean personExists(long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ?", Integer.class, id);
        return n != null && n > 0;
    }

    /**
     * Undoes the merge: the merged person is back at the end of the sheet's list, with their dated grades and terms,
     * the claims that came from them still with the other (as they are now, at the list order they had) and their own
     * aliases still the other's; the alias their name became goes. Everything else stays.
     */
    public void undo(Merge merge) {
        long id = merge.id();
        long f = merge.fromId();
        long t = merge.intoId();
        String sheet = merge.sheetId();
        if (merge.nameAliasId() != null) {
            jdbc.update("DELETE FROM person_alias WHERE id = ? AND person_id = ?", merge.nameAliasId(), t);
        }
        String cols = columns();
        jdbc.update("INSERT INTO person (" + cols + ") SELECT " + cols + " FROM person_merge_person WHERE merge_id = ?",
                id);
        Long end = jdbc.queryForObject("SELECT COALESCE(MAX(list_position), 0) + 1 FROM person WHERE sheet_id = ?",
                Long.class, sheet);
        jdbc.update("UPDATE person SET list_position = ?, version = version + 1 WHERE id = ?", end, f);
        jdbc.update("INSERT INTO person_grade (person_id, from_date, grade) SELECT ?, from_date, grade"
                + " FROM person_merge_grade WHERE merge_id = ?", f, id);
        jdbc.update("INSERT INTO person_terms (person_id, from_date, days) SELECT ?, from_date, days"
                + " FROM person_merge_terms WHERE merge_id = ?", f, id);
        for (Map<String, Object> m : jdbc.queryForList(
                "SELECT claim_id, list_order FROM person_merge_claim WHERE merge_id = ?", id)) {
            jdbc.update("UPDATE claim SET person_id = ?, list_order = COALESCE(?, list_order)"
                    + " WHERE id = ? AND sheet_id = ? AND person_id = ?", f, m.get("list_order"), m.get("claim_id"),
                    sheet, t);
        }
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE person_id = ? AND sheet_id = ?"
                + " AND id IN (SELECT alias_id FROM person_merge_alias WHERE merge_id = ?)", f, t, sheet, id);
        jdbc.update("UPDATE person SET version = version + 1 WHERE id = ?", t);
        jdbc.update("UPDATE person_merge SET undone = TRUE WHERE id = ?", id);
        jdbc.update("DELETE FROM person_merge_person WHERE merge_id = ?", id);
    }
}
