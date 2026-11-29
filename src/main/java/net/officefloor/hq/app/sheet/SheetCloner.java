package net.officefloor.hq.app.sheet;

import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Copies a sheet onto a never-used id: its today, settings (plain and dated), roles, rates, added and retired grades, holidays,
 * void reasons, claim templates, people (grades, terms, contact, aliases, holds, retirements, patrons,
 * place in the list, origin), pools with their members, periods (all open) and claims (status, frozen
 * settled figure, dates, note, tags, reference, proofs, status logs and comments). Not copied:
 * statements (no claim is bound, counts start at 0), closed-period figures, delegations, watches,
 * settle batches, editor locks and claim numbers (the caller numbers the claims afresh).
 */
@Repository
public class SheetCloner {

    private static final String CLAIM_COPY_COLUMNS = "amount, claim_date, note, status, settled_due, opened_by,"
            + " corrects, due_by, due_by_set, deferred_until, proofs, proofs_photo, split_from, late_entry, reminded_on, escalated, waived, held, ref, tags, tags_used,"
            + " void_reason, edited_by, review_user";

    /** The clone's new claim ids by the original's id, in the order they were added to the clone. */
    public record Cloned(Map<Long, Long> claimIds) {
    }

    private final JdbcTemplate jdbc;

    public SheetCloner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the id was ever used (a sheet row exists for it). */
    public boolean used(String id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, id);
        return n != null && n > 0;
    }

    /** Copy the sheet {@code from} onto the never-used id {@code to}, created by {@code by}. */
    public Cloned copy(String from, String to, String by) {
        jdbc.update("INSERT INTO sheet (id, created_by, today, cloned_from) SELECT ?, ?, today, id FROM sheet WHERE id = ?", to, by, from);
        jdbc.update("INSERT INTO sheet_setting (sheet_id, setting_key, setting_val)"
                + " SELECT ?, setting_key, setting_val FROM sheet_setting WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_setting_dated (sheet_id, setting_key, from_date, setting_val)"
                + " SELECT ?, setting_key, from_date, setting_val FROM sheet_setting_dated WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO policy_version (sheet_id, version_no, setting_key, from_date, setting_val)"
                + " SELECT ?, version_no, setting_key, from_date, setting_val FROM policy_version WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role)"
                + " SELECT ?, user_name, role FROM sheet_role WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO rate (sheet_id, grade, pct, from_date, to_date, version, after_seq)"
                + " SELECT ?, grade, pct, from_date, to_date, version, after_seq FROM rate WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, pct, to_date, after_seq)"
                + " SELECT ?, grade, from_date, version, pct, to_date, after_seq FROM rate_version WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO holiday (sheet_id, holiday_date)"
                + " SELECT ?, holiday_date FROM holiday WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO grade (sheet_id, grade)"
                + " SELECT ?, grade FROM grade WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO grade_retired (sheet_id, grade)"
                + " SELECT ?, grade FROM grade_retired WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_tag_used (sheet_id, tag)"
                + " SELECT ?, tag FROM sheet_tag_used WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO void_reason (sheet_id, reason)"
                + " SELECT ?, reason FROM void_reason WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO claim_template (sheet_id, name, amount, note)"
                + " SELECT ?, name, amount, note FROM claim_template WHERE sheet_id = ? ORDER BY id", to, from);
        // Periods all open: no closed or soft-closed state and no fixed figures.
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, cap)"
                + " SELECT ?, name, from_date, to_date, cap FROM period WHERE sheet_id = ? ORDER BY added", to, from);

        // People in list order, each with what is theirs alone.
        Map<Long, Long> personIds = new LinkedHashMap<>();
        for (Long pid : jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY position, id", Long.class, from)) {
            long newId = insert("INSERT INTO person (sheet_id, name, grade, terms, contact, tags, position, origin_sheet,"
                    + " origin_name, retired_from, held) SELECT ?, name, grade, terms, contact, tags, position, origin_sheet,"
                    + " origin_name, retired_from, held FROM person WHERE id = ? AND sheet_id = ?", to, pid, from);
            personIds.put(pid, newId);
            for (String table : List.of("person_hold", "person_retirement"))
                jdbc.update("INSERT INTO " + table + " (sheet_id, person_id, from_date, to_date)"
                        + " SELECT ?, ?, from_date, to_date FROM " + table + " WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                        to, newId, from, pid);
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, from_date, grade)"
                    + " SELECT ?, ?, from_date, grade FROM person_grade WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                    to, newId, from, pid);
            jdbc.update("INSERT INTO person_terms (sheet_id, person_id, from_date, terms)"
                    + " SELECT ?, ?, from_date, terms FROM person_terms WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                    to, newId, from, pid);
            jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias)"
                    + " SELECT ?, ?, alias FROM person_alias WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                    to, newId, from, pid);
        }
        jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY id", (RowCallbackHandler) rs -> {
            Long p = personIds.get(rs.getLong(1)), patron = personIds.get(rs.getLong(2));
            if (p != null && patron != null)
                jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id) VALUES (?, ?, ?)", to, p, patron);
        }, from);

        // Pools, then their members (a person or another pool), in the order added.
        Map<Long, Long> poolIds = new HashMap<>();
        for (Long poolId : jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? ORDER BY id", Long.class, from))
            poolIds.put(poolId, insert("INSERT INTO pool (sheet_id, name) SELECT ?, name FROM pool WHERE id = ? AND sheet_id = ?",
                    to, poolId, from));
        jdbc.query("SELECT pool_id, person_id, member_pool_id, share, from_date, to_date FROM pool_member"
                + " WHERE sheet_id = ? ORDER BY id", (RowCallbackHandler) rs -> {
                    Long pool = poolIds.get(rs.getLong(1));
                    long person = rs.getLong(2);
                    Long personId = rs.wasNull() ? null : personIds.get(person);
                    long member = rs.getLong(3);
                    Long memberPool = rs.wasNull() ? null : poolIds.get(member);
                    if (pool == null || (personId == null && memberPool == null)) return;
                    jdbc.update("INSERT INTO pool_member (sheet_id, pool_id, person_id, member_pool_id, share, from_date, to_date)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?)", to, pool, personId, memberPool, rs.getBigDecimal(4),
                            rs.getDate(5), rs.getDate(6));
                }, from);

        // Crews with their leads, then their members, in the order added.
        Map<Long, Long> crewIds = new HashMap<>();
        for (Map<String, Object> c : jdbc.queryForList("SELECT id, lead_id FROM crew WHERE sheet_id = ? ORDER BY id", from)) {
            long crewId = ((Number) c.get("ID")).longValue();
            Long lead = personIds.get(((Number) c.get("LEAD_ID")).longValue());
            if (lead == null) continue;
            crewIds.put(crewId, insert("INSERT INTO crew (sheet_id, name, lead_id) SELECT ?, name, ? FROM crew WHERE id = ? AND sheet_id = ?",
                    to, lead, crewId, from));
        }
        jdbc.query("SELECT crew_id, person_id FROM crew_member WHERE sheet_id = ? ORDER BY id", (RowCallbackHandler) rs -> {
            Long crew = crewIds.get(rs.getLong(1));
            Long person = personIds.get(rs.getLong(2));
            if (crew != null && person != null)
                jdbc.update("INSERT INTO crew_member (sheet_id, crew_id, person_id) VALUES (?, ?, ?)", to, crew, person);
        }, from);

        // Claims person by person in list order, each person's in the order they were added.
        Map<Long, Long> claimIds = new LinkedHashMap<>();
        for (Map.Entry<Long, Long> person : personIds.entrySet()) {
            for (Long claimId : jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ?"
                    + " ORDER BY list_order, id", Long.class, from, person.getKey())) {
                long newClaim = insert("INSERT INTO claim (sheet_id, person_id, list_order, added_seq, " + CLAIM_COPY_COLUMNS
                        + ") SELECT ?, ?, (SELECT COALESCE(MAX(o.list_order), 0) + 1 FROM claim o WHERE o.sheet_id = ?),"
                        + " COALESCE(added_seq, id), " + CLAIM_COPY_COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ?",
                        to, person.getValue(), to, claimId, from);
                claimIds.put(claimId, newClaim);
                jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, on_date, due)"
                        + " SELECT ?, ?, status, by_user, on_date, due FROM claim_log WHERE sheet_id = ? AND claim_id = ? ORDER BY seq",
                        to, newClaim, from, claimId);
                jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, on_date, text)"
                        + " SELECT ?, ?, by_user, on_date, text FROM claim_comment WHERE sheet_id = ? AND claim_id = ? ORDER BY seq",
                        to, newClaim, from, claimId);
                jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit)"
                        + " SELECT ?, ?, label, qty, unit FROM claim_line WHERE sheet_id = ? AND claim_id = ? ORDER BY seq",
                        to, newClaim, from, claimId);
            }
        }
        return new Cloned(claimIds);
    }

    /** The sheet's today when each claim of the sheet was first opened, by claim id (never opened: absent). */
    public Map<Long, LocalDate> firstOpenedOn(String sheetId) {
        Map<Long, LocalDate> out = new HashMap<>();
        jdbc.query("SELECT claim_id, MIN(on_date) FROM claim_log WHERE sheet_id = ? AND status = 'OPEN' GROUP BY claim_id",
                (RowCallbackHandler) rs -> out.put(rs.getLong(1), rs.getDate(2).toLocalDate()), sheetId);
        return out;
    }

    private long insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] { "ID" });
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }
}
