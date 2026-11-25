package net.officefloor.hq.app.sheet;

import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Copies a sheet to a sheet id never used: its today, settings, roles, permissions, delegations,
 * rates, holidays, void reasons, tags, templates, people (grades, terms, contacts, aliases, holds,
 * retirements, patrons), pools, periods (all open, with no fixed figures) and claims (status, frozen
 * figures, dates, notes, logs, comments; unbound from any statement). Statements, watches and the
 * sheet's as-of history are not copied. The claims that had a number are returned, to be numbered
 * afresh on the clone.
 */
@Repository
public class SheetCloner {

    /** A copied claim that had a number: its id on the clone, its old number and the sheet's today when
     *  it was opened. */
    public record ToNumber(long id, String oldNumber, LocalDate openedOn) {
    }

    private final JdbcTemplate jdbc;

    public SheetCloner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Copy sheet {@code from} to the new sheet {@code to}; returns the claims to number, in the order
     *  they are to be numbered (the today when each was opened, then the order added on the clone). */
    public synchronized List<ToNumber> copy(String from, String to, String user) {
        jdbc.update("INSERT INTO sheet (id, created_by, today, policy_date, period_numbering_from, grace_days,"
                + " entry_date, settle_batches, pot, parent_id, fiscal_start_month, alert_threshold, escalate_after, review_sla, pending_sla, proof_kinds, default_grade, score_mid, score_high, score_log, max_open, cloned_from)"
                + " SELECT ?, ?, today, policy_date, period_numbering_from, grace_days, entry_date, settle_batches,"
                + " pot, parent_id, fiscal_start_month, alert_threshold, escalate_after, review_sla, pending_sla, proof_kinds, default_grade, score_mid, score_high, score_log, max_open, id FROM sheet WHERE id = ?", to, user, from);
        jdbc.update("INSERT INTO setting_value (sheet_id, setting_key, from_date, amount)"
                + " SELECT ?, setting_key, from_date, amount FROM setting_value WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO policy_version (sheet_id, version, setting_key, setting_value, from_date, set_by, set_at)"
                + " SELECT ?, version, setting_key, setting_value, from_date, set_by, set_at FROM policy_version WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_permission (sheet_id, action, roles)"
                + " SELECT ?, action, roles FROM sheet_permission WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role, set_by, set_at)"
                + " SELECT ?, user_name, role, set_by, set_at FROM sheet_role WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, from_date, to_date, delegated_by, set_at)"
                + " SELECT ?, user_name, from_date, to_date, delegated_by, set_at FROM sheet_delegation"
                + " WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO rate (sheet_id, grade, rate_bp, set_by, set_at, from_date, to_date, version, forward_after)"
                + " SELECT ?, grade, rate_bp, set_by, set_at, from_date, to_date, version, forward_after FROM rate WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, rate_bp, to_date, set_by, set_at, forward_after)"
                + " SELECT ?, grade, from_date, version, rate_bp, to_date, set_by, set_at, forward_after FROM rate_version WHERE sheet_id = ?",
                to, from);
        jdbc.update("INSERT INTO sheet_holiday (sheet_id, holiday_date, added_by)"
                + " SELECT ?, holiday_date, added_by FROM sheet_holiday WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_void_reason (sheet_id, reason, added_by)"
                + " SELECT ?, reason, added_by FROM sheet_void_reason WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO sheet_grade (sheet_id, grade, added_by)"
                + " SELECT ?, grade, added_by FROM sheet_grade WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO sheet_grade_retired (sheet_id, grade, retired_by)"
                + " SELECT ?, grade, retired_by FROM sheet_grade_retired WHERE sheet_id = ? ORDER BY id", to, from);
        jdbc.update("INSERT INTO sheet_tag (sheet_id, tag) SELECT ?, tag FROM sheet_tag WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO claim_template (sheet_id, name, cents, note, saved_by)"
                + " SELECT ?, name, cents, note, saved_by FROM claim_template WHERE sheet_id = ? ORDER BY id", to, from);

        Map<Long, Long> people = copyPeople(from, to);
        copyPools(from, to, people);
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, added_by, added_at, claim_cap)"
                + " SELECT ?, name, from_date, to_date, added_by, added_at, claim_cap FROM period WHERE sheet_id = ? ORDER BY id",
                to, from);
        return copyClaims(from, to, people);
    }

    private Map<Long, Long> copyPeople(String from, String to) {
        Map<Long, Long> ids = new HashMap<>();
        List<Long> order = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY list_pos, id",
                Long.class, from);
        for (long oldId : order) {
            long newId = insert("INSERT INTO person (sheet_id, name, grade, created_by, created_at, version, retired_from,"
                    + " held, terms_days, contact, origin_sheet, tags)"
                    + " SELECT ?, name, grade, created_by, created_at, version, retired_from, held, terms_days, contact,"
                    + " origin_sheet, tags FROM person WHERE sheet_id = ? AND id = ?", to, from, oldId);
            jdbc.update("UPDATE person SET list_pos = id WHERE id = ?", newId);
            ids.put(oldId, newId);
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date, set_by, set_at)"
                    + " SELECT ?, ?, grade, from_date, set_by, set_at FROM person_grade WHERE person_id = ?",
                    to, newId, oldId);
            jdbc.update("INSERT INTO person_terms_from (sheet_id, person_id, terms_days, from_date, set_by, set_at)"
                    + " SELECT ?, ?, terms_days, from_date, set_by, set_at FROM person_terms_from WHERE person_id = ?",
                    to, newId, oldId);
            jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, created_by, created_at)"
                    + " SELECT ?, ?, alias, created_by, created_at FROM person_alias WHERE sheet_id = ? AND person_id = ?"
                    + " ORDER BY id", to, newId, from, oldId);
            jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date, created_by, created_at)"
                    + " SELECT ?, ?, from_date, to_date, created_by, created_at FROM person_hold"
                    + " WHERE sheet_id = ? AND person_id = ? ORDER BY id", to, newId, from, oldId);
            jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date, created_by, created_at)"
                    + " SELECT ?, ?, from_date, to_date, created_by, created_at FROM person_retirement"
                    + " WHERE sheet_id = ? AND person_id = ? ORDER BY id", to, newId, from, oldId);
        }
        for (Map<String, Object> r : jdbc.queryForList("SELECT person_id, patron_id, created_by, created_at"
                + " FROM person_patron WHERE sheet_id = ? ORDER BY created_at, patron_id", from)) {
            Long person = ids.get(((Number) r.get("PERSON_ID")).longValue());
            Long patron = ids.get(((Number) r.get("PATRON_ID")).longValue());
            if (person == null || patron == null) continue;
            jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id, created_by, created_at)"
                    + " VALUES (?, ?, ?, ?, ?)", to, person, patron, r.get("CREATED_BY"), r.get("CREATED_AT"));
        }
        return ids;
    }

    private void copyPools(String from, String to, Map<Long, Long> people) {
        Map<Long, Long> pools = new HashMap<>();
        for (long oldId : jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? ORDER BY id", Long.class, from)) {
            pools.put(oldId, insert("INSERT INTO pool (sheet_id, name, added_by)"
                    + " SELECT ?, name, added_by FROM pool WHERE id = ?", to, oldId));
        }
        if (pools.isEmpty()) return;
        for (Map<String, Object> r : jdbc.queryForList("SELECT m.pool_id, m.person_id, m.member_pool_id, m.share,"
                + " m.added_by, m.from_date, m.to_date FROM pool_member m JOIN pool p ON p.id = m.pool_id"
                + " WHERE p.sheet_id = ? ORDER BY m.id", from)) {
            Long pool = pools.get(((Number) r.get("POOL_ID")).longValue());
            Object person = r.get("PERSON_ID");
            Object memberPool = r.get("MEMBER_POOL_ID");
            Long newPerson = person == null ? null : people.get(((Number) person).longValue());
            Long newMemberPool = memberPool == null ? null : pools.get(((Number) memberPool).longValue());
            if (pool == null || (newPerson == null) == (newMemberPool == null)) continue;
            jdbc.update("INSERT INTO pool_member (pool_id, person_id, member_pool_id, share, added_by, from_date, to_date)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?)", pool, newPerson, newMemberPool, r.get("SHARE"), r.get("ADDED_BY"),
                    r.get("FROM_DATE"), r.get("TO_DATE"));
        }
    }

    private List<ToNumber> copyClaims(String from, String to, Map<Long, Long> people) {
        List<ToNumber> numbered = new ArrayList<>();
        List<Long> order = jdbc.queryForList("SELECT p.id FROM person p WHERE p.sheet_id = ? ORDER BY p.list_pos, p.id",
                Long.class, from);
        for (long oldPerson : order) {
            long newPerson = people.get(oldPerson);
            for (Map<String, Object> c : jdbc.queryForList("SELECT id, number, claim_date FROM claim"
                    + " WHERE sheet_id = ? AND person_id = ? ORDER BY id", from, oldPerson)) {
                long oldId = ((Number) c.get("ID")).longValue();
                long newId = insert("INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, created_by,"
                        + " created_at, status, due_cents, opened_by, stated, stated_cents, corrects_number, due_by,"
                        + " due_by_set, deferred_until, proofs, photo_proofs, split_from, late_entry, reminded_on, escalated, waived, held, review_user, ref, tags, void_reason, edited_by,"
                        + " terms_days, settle_batch, list_seq, added_seq)"
                        + " SELECT ?, ?, amount_cents, claim_date, note, created_by, created_at, status, due_cents,"
                        + " opened_by, FALSE, NULL, corrects_number, due_by, due_by_set, deferred_until, proofs, photo_proofs, split_from,"
                        + " late_entry, reminded_on, escalated, waived, held, review_user, ref, tags, void_reason, edited_by, terms_days, settle_batch, list_seq,"
                        + " COALESCE(added_seq, id) FROM claim WHERE sheet_id = ? AND id = ?", to, newPerson, from, oldId);
                jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, on_date, due)"
                        + " SELECT ?, ?, status, by_user, on_date, due FROM claim_log WHERE sheet_id = ? AND claim_id = ?"
                        + " ORDER BY id", to, newId, from, oldId);
                jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, on_date, body)"
                        + " SELECT ?, ?, by_user, on_date, body FROM claim_comment WHERE sheet_id = ? AND claim_id = ?"
                        + " ORDER BY id", to, newId, from, oldId);
                jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit_cents)"
                        + " SELECT ?, ?, label, qty, unit_cents FROM claim_line WHERE sheet_id = ? AND claim_id = ?"
                        + " ORDER BY id", to, newId, from, oldId);
                for (Map<String, Object> sh : jdbc.queryForList("SELECT person_id, share_bp FROM claim_share"
                        + " WHERE sheet_id = ? AND claim_id = ? ORDER BY id", from, oldId)) {
                    Long holder = people.get(((Number) sh.get("PERSON_ID")).longValue());
                    if (holder != null)
                        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share_bp) VALUES (?, ?, ?, ?)",
                                to, newId, holder, sh.get("SHARE_BP"));
                }
                String number = (String) c.get("NUMBER");
                if (number == null) continue;
                List<java.sql.Date> opened = jdbc.queryForList("SELECT on_date FROM claim_log WHERE sheet_id = ?"
                        + " AND claim_id = ? AND status = 'OPEN' ORDER BY id FETCH FIRST 1 ROW ONLY",
                        java.sql.Date.class, from, oldId);
                LocalDate on = opened.isEmpty() ? ((java.sql.Date) c.get("CLAIM_DATE")).toLocalDate()
                        : opened.get(0).toLocalDate();
                numbered.add(new ToNumber(newId, number, on));
            }
        }
        // numbers are given afresh: none is held until each is numbered on the clone
        jdbc.update("UPDATE claim SET number = NULL WHERE sheet_id = ?", to);
        numbered.sort(Comparator.comparing(ToNumber::openedOn).thenComparingLong(ToNumber::id));
        return numbered;
    }

    /** After the copied claims were numbered afresh, point the claims that correct or were split from
     *  one of them at its new number (old number to new). */
    public void renumberLinks(String sheetId, Map<String, String> numbers) {
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT id, corrects_number, split_from FROM claim WHERE sheet_id = ?", sheetId)) {
            long id = ((Number) r.get("ID")).longValue();
            String corrects = (String) r.get("CORRECTS_NUMBER");
            String split = (String) r.get("SPLIT_FROM");
            if (corrects != null && numbers.containsKey(corrects))
                jdbc.update("UPDATE claim SET corrects_number = ? WHERE id = ?", numbers.get(corrects), id);
            if (split != null && numbers.containsKey(split))
                jdbc.update("UPDATE claim SET split_from = ? WHERE id = ?", numbers.get(split), id);
        }
    }

    private long insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] {"ID"});
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).longValue();
    }
}
