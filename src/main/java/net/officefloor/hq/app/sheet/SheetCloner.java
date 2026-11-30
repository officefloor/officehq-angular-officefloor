package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.claim.ClaimRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Copies a sheet to a sheet id never used. The clone gets the sheet's today, settings, roles, rates,
 * holidays, void reasons, templates, people (grades, terms, contacts, aliases, holds, retirements,
 * patrons), pools, crews, periods (all open) and claims (status, frozen figures, dates, notes, logs, comments and
 * tags). Claims that carry a number are numbered afresh by the clone's own numbering, in the order the
 * originals were opened (by the sheet's today when each was opened, then by the order they were added to the
 * clone: person by person in the order the people were added, each person's claims in the order they were added);
 * the numbers a correction or a split names follow them. Statements, watches, delegations, settle batches,
 * editor locks and the figures last reported are not copied.
 */
@Repository
public class SheetCloner {

    private final JdbcTemplate jdbc;
    private final ClaimRepository claims;

    public SheetCloner(JdbcTemplate jdbc, ClaimRepository claims) {
        this.jdbc = jdbc;
        this.claims = claims;
    }

    /** Clones the sheet to the other id, by the user; false (nothing written) when that id is in use. */
    public boolean cloneTo(String from, String to, String by) {
        // hold this sheet still while it is read
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", rs -> {
        }, from);
        LocalDate today = jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", Date.class, from).toLocalDate();
        int created = jdbc.update(
                "MERGE INTO sheet s USING (VALUES (CAST(? AS VARCHAR(200)), CAST(? AS VARCHAR(200)), CAST(? AS DATE))) v(id, created_by, today)"
                        + " ON s.id = v.id"
                        + " WHEN NOT MATCHED THEN INSERT (id, created_by, today) VALUES (v.id, v.created_by, v.today)",
                to, by, Date.valueOf(today));
        if (created == 0) return false;
        jdbc.update("UPDATE sheet SET cloned_from = ? WHERE id = ?", from, to);

        // the sheet's own rows: settings, roles, rates, holidays, void reasons, templates, notes (and their history)
        for (String table : List.of("sheet_setting", "sheet_setting_dated", "sheet_setting_log", "sheet_setting_dated_log", "policy_version",
                "sheet_role", "sheet_role_log", "rate", "rate_log", "rate_version", "holiday", "void_reason", "claim_template", "sheet_note", "grade", "grade_retired")) {
            copy(table, from, to, Map.of());
        }

        // people, with ids given afresh
        Map<Long, Long> people = new HashMap<>();
        for (Map<String, Object> row : rows("SELECT * FROM person WHERE sheet_id = ? ORDER BY id", from)) {
            Map<String, Object> over = new HashMap<>();
            over.put("STATEMENT_COUNT", 0);
            over.put("STATED_TOTAL", null);
            over.put("STATEMENT_DATE", null);
            people.put(id(row), insert("person", row, to, over, Set.of("NAME_KEY")));
        }
        for (String table : List.of("person_grade", "person_grade_log", "person_edit_log", "person_hold", "person_retire_log",
                "person_retirement", "person_alias", "person_terms")) {
            for (Map<String, Object> row : rows("SELECT * FROM " + table + " WHERE sheet_id = ? ORDER BY "
                    + (table.equals("person_grade") || table.equals("person_terms") ? "person_id" : "id"), from)) {
                Long person = people.get(((Number) row.get("PERSON_ID")).longValue());
                if (person == null) continue;
                insert(table, row, to, Map.of("PERSON_ID", person), Set.of("ALIAS_KEY"));
            }
        }
        for (Map<String, Object> row : rows("SELECT * FROM person_patron WHERE sheet_id = ? ORDER BY named_seq", from)) {
            Long person = people.get(((Number) row.get("PERSON_ID")).longValue());
            Long patron = people.get(((Number) row.get("PATRON_ID")).longValue());
            if (person == null || patron == null) continue;
            insert("person_patron", row, to, Map.of("PERSON_ID", person, "PATRON_ID", patron), Set.of("NAMED_SEQ"));
        }

        // periods, all open
        for (Map<String, Object> row : rows("SELECT * FROM period WHERE sheet_id = ? ORDER BY id", from)) {
            Map<String, Object> over = new HashMap<>();
            over.put("CLOSED", false);
            over.put("SOFT", false);
            over.put("CLOSED_TOTAL", null);
            over.put("CLOSED_BY", null);
            over.put("REOPENED_BY", null);
            insert("period", row, to, over, Set.of("NAME_KEY"));
        }

        // pools, then their members (a person or another pool)
        Map<Long, Long> pools = new HashMap<>();
        for (Map<String, Object> row : rows("SELECT * FROM pool WHERE sheet_id = ? ORDER BY id", from)) {
            pools.put(id(row), insert("pool", row, to, Map.of(), Set.of()));
        }
        for (Map<String, Object> row : rows("SELECT m.* FROM pool_member m JOIN pool p ON p.id = m.pool_id"
                + " WHERE p.sheet_id = ? ORDER BY m.id", from)) {
            Map<String, Object> over = new HashMap<>();
            over.put("POOL_ID", pools.get(((Number) row.get("POOL_ID")).longValue()));
            Object person = row.get("PERSON_ID");
            Object member = row.get("MEMBER_POOL_ID");
            over.put("PERSON_ID", person == null ? null : people.get(((Number) person).longValue()));
            over.put("MEMBER_POOL_ID", member == null ? null : pools.get(((Number) member).longValue()));
            if (person != null && over.get("PERSON_ID") == null) continue;
            insertRow("pool_member", row, over, Set.of("ID"));
        }

        // crews (each with its lead), then their members
        Map<Long, Long> crews = new HashMap<>();
        for (Map<String, Object> row : rows("SELECT * FROM crew WHERE sheet_id = ? ORDER BY id", from)) {
            Object leadId = row.get("LEAD_ID");
            if (leadId == null) {
                crews.put(id(row), insert("crew", row, to, Map.of(), Set.of()));
                continue;
            }
            Long lead = people.get(((Number) leadId).longValue());
            if (lead == null) continue;
            crews.put(id(row), insert("crew", row, to, Map.of("LEAD_ID", lead), Set.of()));
        }
        for (Map<String, Object> row : rows("SELECT m.* FROM crew_member m JOIN crew c ON c.id = m.crew_id"
                + " WHERE c.sheet_id = ? ORDER BY m.id", from)) {
            Long crew = crews.get(((Number) row.get("CREW_ID")).longValue());
            Long person = people.get(((Number) row.get("PERSON_ID")).longValue());
            if (crew == null || person == null) continue;
            insertRow("crew_member", row, Map.of("CREW_ID", crew, "PERSON_ID", person), Set.of("ID"));
        }

        // claims, with ids given afresh and no number yet, added person by person in the order the people were added
        Map<Long, Long> claimIds = new HashMap<>();
        for (Map<String, Object> row : rows("SELECT * FROM claim WHERE sheet_id = ? ORDER BY person_id, id", from)) {
            Long person = people.get(((Number) row.get("PERSON_ID")).longValue());
            if (person == null) continue;
            Map<String, Object> over = new HashMap<>();
            over.put("PERSON_ID", person);
            over.put("CLAIM_NUMBER", null);
            over.put("STATED", false);
            over.put("STATED_DUE", null);
            over.put("LOCKED_BY", null);
            over.put("SETTLE_BATCH", null);
            over.put("SETTLE_BATCH_ON", null);
            claimIds.put(id(row), insert("claim", row, to, over, Set.of("LISTED")));
        }
        // each claim stands in its person's list where the original did
        for (Long original : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? ORDER BY listed, id", Long.class, from)) {
            Long copy = claimIds.get(original);
            if (copy != null) jdbc.update("UPDATE claim SET listed = NEXT VALUE FOR claim_listed_seq WHERE id = ?", copy);
        }
        // numbers afresh, in the order the originals were opened, then by the order they were added to the clone
        Map<String, String> numbers = new HashMap<>();
        List<Object[]> numbered = jdbc.query("SELECT c.id, c.due_by, c.claim_number, (SELECT MIN(l.log_date) FROM claim_log l"
                + " WHERE l.sheet_id = c.sheet_id AND l.claim_id = c.id AND l.status = 'OPEN') AS opened_on"
                + " FROM claim c WHERE c.sheet_id = ? AND c.claim_number IS NOT NULL ORDER BY opened_on NULLS FIRST, c.person_id, c.id",
                (rs, n) -> new Object[] { rs.getLong(1), rs.getDate(2).toLocalDate(), rs.getString(3) }, from);
        for (Object[] claim : numbered) {
            Long copy = claimIds.get((Long) claim[0]);
            if (copy == null) continue;
            String number = claims.nextNumber(to, (LocalDate) claim[1]);
            jdbc.update("UPDATE claim SET claim_number = ? WHERE id = ?", number, copy);
            numbers.put((String) claim[2], number);
        }
        for (Map<String, Object> row : rows("SELECT id, corrects, split_from FROM claim WHERE sheet_id = ?"
                + " AND (corrects IS NOT NULL OR split_from IS NOT NULL)", from)) {
            Long copy = claimIds.get(id(row));
            if (copy == null) continue;
            Object corrects = row.get("CORRECTS");
            Object splitFrom = row.get("SPLIT_FROM");
            jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ?",
                    corrects == null ? null : numbers.getOrDefault(corrects.toString(), corrects.toString()),
                    splitFrom == null ? null : numbers.getOrDefault(splitFrom.toString(), splitFrom.toString()), copy);
        }
        for (String table : List.of("claim_log", "claim_comment", "claim_void", "claim_line")) {
            for (Map<String, Object> row : rows("SELECT * FROM " + table + " WHERE sheet_id = ?"
                    + (table.equals("claim_void") ? " ORDER BY claim_id" : " ORDER BY id"), from)) {
                Long copy = claimIds.get(((Number) row.get("CLAIM_ID")).longValue());
                if (copy == null) continue;
                insert(table, row, to, Map.of("CLAIM_ID", copy), Set.of());
            }
        }
        for (Map<String, Object> row : rows("SELECT * FROM claim_share WHERE sheet_id = ? ORDER BY id", from)) {
            Long claim = claimIds.get(((Number) row.get("CLAIM_ID")).longValue());
            Long person = people.get(((Number) row.get("PERSON_ID")).longValue());
            if (claim == null || person == null) continue;
            insert("claim_share", row, to, Map.of("CLAIM_ID", claim, "PERSON_ID", person), Set.of());
        }
        copy("sheet_tag", from, to, Map.of());
        // the clone's claims stand in its history as they are now
        List<Long> copies = new ArrayList<>(claimIds.values());
        copies.sort(null);
        for (Long copy : copies) claims.snapshot(to, copy);
        return true;
    }

    private List<Map<String, Object>> rows(String sql, Object... args) {
        return jdbc.queryForList(sql, args);
    }

    private static long id(Map<String, Object> row) {
        return ((Number) row.get("ID")).longValue();
    }

    /** Copies every row of the table on the sheet to the other sheet, as is but for the overrides (ids given afresh). */
    private void copy(String table, String from, String to, Map<String, Object> over) {
        boolean hasId = !rows("SELECT column_name FROM information_schema.columns WHERE table_name = ? AND column_name = 'ID'",
                table.toUpperCase()).isEmpty();
        for (Map<String, Object> row : rows("SELECT * FROM " + table + " WHERE sheet_id = ?" + (hasId ? " ORDER BY id" : ""), from)) {
            insert(table, row, to, over, Set.of());
        }
    }

    /** Inserts the row on the other sheet with the overrides, leaving out its id and the skipped columns; the new id (or null). */
    private Long insert(String table, Map<String, Object> row, String to, Map<String, Object> over, Set<String> skip) {
        Map<String, Object> values = new HashMap<>(over);
        values.put("SHEET_ID", to);
        Set<String> left = new java.util.HashSet<>(skip);
        left.add("ID");
        return insertRow(table, row, values, left);
    }

    private Long insertRow(String table, Map<String, Object> row, Map<String, Object> over, Set<String> skip) {
        List<String> columns = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        for (Map.Entry<String, Object> e : row.entrySet()) {
            String column = e.getKey().toUpperCase();
            if (skip.contains(column)) continue;
            columns.add(column);
            values.add(over.containsKey(column) ? over.get(column) : e.getValue());
        }
        String sql = "INSERT INTO " + table + " (" + String.join(", ", columns) + ") VALUES ("
                + String.join(", ", java.util.Collections.nCopies(columns.size(), "?")) + ")";
        boolean hasId = row.containsKey("ID");
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = hasId ? con.prepareStatement(sql, new String[] { "ID" })
                    : con.prepareStatement(sql, Statement.NO_GENERATED_KEYS);
            for (int i = 0; i < values.size(); i++) ps.setObject(i + 1, values.get(i));
            return ps;
        }, keys);
        return hasId && keys.getKey() != null ? keys.getKey().longValue() : null;
    }
}
