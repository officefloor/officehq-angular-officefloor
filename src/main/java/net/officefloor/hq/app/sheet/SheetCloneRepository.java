package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.ClaimNumbering;
import net.officefloor.hq.app.claim.ClaimRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Copies a sheet to a new, never used id: its today, settings, roles, delegations, permissions, rates, holidays,
 * void reasons, templates, notes, used tags, people (grades, terms, contacts, aliases, holds, retirements, patrons in the
 * order named, plans with the dates they have made claims for), pools and members, periods (all open, nothing fixed) and claims (status, frozen figures, dates,
 * notes, tags, references, logs, comments and lines). Statements are not copied: every person starts with none and every
 * claim unbound. Each claim that had a number is numbered afresh by the clone's own numbering, in the order the
 * originals were opened (the sheet's today when each was first opened, then the order they were added to the
 * clone); a correction or split names the claim it refers to by that new number.
 */
@Repository
public class SheetCloneRepository {

    private final JdbcTemplate jdbc;
    private final ClaimRepository claims;
    private final ClaimNumbering numbering;

    public SheetCloneRepository(JdbcTemplate jdbc, ClaimRepository claims, ClaimNumbering numbering) {
        this.jdbc = jdbc;
        this.claims = claims;
        this.numbering = numbering;
    }

    /** Copies sheet {@code from} to the new sheet {@code to}, created by {@code user}. */
    public void copy(String from, String to, String user) {
        jdbc.update("INSERT INTO sheet (id, created_by, today, last_claim_number, clerk_limit_cents, floor_cents,"
                + " terms_days, late_pct_bp, policy_date, period_numbering_from, grace_days, archived, entry_date,"
                + " cap_cents, pot_cents, parent_id, fiscal_start_month, alert_threshold_cents, escalate_after_days, proof_kinds, default_grade, score_mid, score_high, score_log, cloned_from)"
                + " SELECT ?, ?, today, 0, clerk_limit_cents, floor_cents, terms_days, late_pct_bp, policy_date,"
                + " period_numbering_from, grace_days, FALSE, entry_date, cap_cents, pot_cents, parent_id, fiscal_start_month, alert_threshold_cents, escalate_after_days, proof_kinds, default_grade, score_mid, score_high, score_log, ?"
                + " FROM sheet WHERE id = ?", to, user, from, from);

        jdbc.update("INSERT INTO setting_value (sheet_id, setting_key, from_date, value_num)"
                + " SELECT ?, setting_key, from_date, value_num FROM setting_value WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_grade_terms (sheet_id, grade, terms_days)"
                + " SELECT ?, grade, terms_days FROM sheet_grade_terms WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_permission (sheet_id, action, roles)"
                + " SELECT ?, action, roles FROM sheet_permission WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_role (sheet_id, user_name, role)"
                + " SELECT ?, user_name, role FROM sheet_role WHERE sheet_id = ?", to, from);
        for (Long id : ids("SELECT id FROM sheet_delegation WHERE sheet_id = ? ORDER BY id", from)) {
            jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, from_date, to_date, delegator)"
                    + " SELECT ?, user_name, from_date, to_date, delegator FROM sheet_delegation WHERE id = ?", to, id);
        }
        jdbc.update("INSERT INTO rate (sheet_id, grade, rate_bp, from_date, to_date, version, forward_after)"
                + " SELECT ?, grade, rate_bp, from_date, to_date, version, forward_after FROM rate WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO rate_version (sheet_id, grade, from_date, version, rate_bp, to_date, forward_after)"
                + " SELECT ?, grade, from_date, version, rate_bp, to_date, forward_after FROM rate_version WHERE sheet_id = ?"
                + " ORDER BY id", to, from);
        jdbc.update("INSERT INTO holiday (sheet_id, holiday_date)"
                + " SELECT ?, holiday_date FROM holiday WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO sheet_grade (sheet_id, grade)"
                + " SELECT ?, grade FROM sheet_grade WHERE sheet_id = ?", to, from);
        jdbc.update("INSERT INTO retired_grade (sheet_id, grade)"
                + " SELECT ?, grade FROM retired_grade WHERE sheet_id = ?", to, from);
        for (Long id : ids("SELECT id FROM void_reason WHERE sheet_id = ? ORDER BY id", from)) {
            jdbc.update("INSERT INTO void_reason (sheet_id, reason) SELECT ?, reason FROM void_reason WHERE id = ?",
                    to, id);
        }
        for (Long id : ids("SELECT id FROM claim_template WHERE sheet_id = ? ORDER BY id", from)) {
            jdbc.update("INSERT INTO claim_template (sheet_id, name, amount_cents, note)"
                    + " SELECT ?, name, amount_cents, note FROM claim_template WHERE id = ?", to, id);
        }
        for (Long id : ids("SELECT id FROM sheet_note WHERE sheet_id = ? ORDER BY id", from)) {
            jdbc.update("INSERT INTO sheet_note (sheet_id, added_on, added_by, text)"
                    + " SELECT ?, added_on, added_by, text FROM sheet_note WHERE id = ?", to, id);
        }
        jdbc.update("INSERT INTO sheet_tag (sheet_id, tag) SELECT ?, tag FROM sheet_tag WHERE sheet_id = ?", to, from);

        // people, in list order, keeping their places
        Map<Long, Long> people = new HashMap<>();
        for (Long id : ids("SELECT id FROM person WHERE sheet_id = ? ORDER BY list_position, id", from)) {
            people.put(id, insertCopy("INSERT INTO person (sheet_id, name, grade, version, statement_count,"
                    + " stated_total_cents, statement_date, retired_from, terms, contact, tags, list_position, origin_sheet_id)"
                    + " SELECT ?, name, grade, 0, 0, NULL, NULL, retired_from, terms, contact, tags, list_position,"
                    + " origin_sheet_id FROM person WHERE id = ?", to, id));
        }
        for (Map.Entry<Long, Long> p : people.entrySet()) {
            jdbc.update("INSERT INTO person_grade (person_id, from_date, grade)"
                    + " SELECT ?, from_date, grade FROM person_grade WHERE person_id = ?", p.getValue(), p.getKey());
            jdbc.update("INSERT INTO person_terms (person_id, from_date, days)"
                    + " SELECT ?, from_date, days FROM person_terms WHERE person_id = ?", p.getValue(), p.getKey());
        }
        for (Long id : ids("SELECT h.id FROM person_hold h JOIN person p ON p.id = h.person_id"
                + " WHERE p.sheet_id = ? ORDER BY h.id", from)) {
            jdbc.update("INSERT INTO person_hold (person_id, from_date, to_date)"
                    + " SELECT ?, from_date, to_date FROM person_hold WHERE id = ?", people.get(owner("person_hold", id)), id);
        }
        for (Long id : ids("SELECT r.id FROM person_retirement r JOIN person p ON p.id = r.person_id"
                + " WHERE p.sheet_id = ? ORDER BY r.id", from)) {
            jdbc.update("INSERT INTO person_retirement (person_id, from_date, to_date)"
                    + " SELECT ?, from_date, to_date FROM person_retirement WHERE id = ?",
                    people.get(owner("person_retirement", id)), id);
        }
        for (Long id : ids("SELECT s.id FROM person_snapshot s JOIN person p ON p.id = s.person_id"
                + " WHERE p.sheet_id = ? ORDER BY s.id", from)) {
            jdbc.update("INSERT INTO person_snapshot (person_id, left_date, due_cents)"
                    + " SELECT ?, left_date, due_cents FROM person_snapshot WHERE id = ?",
                    people.get(owner("person_snapshot", id)), id);
        }
        for (Long id : ids("SELECT a.id FROM person_alias a JOIN person p ON p.id = a.person_id"
                + " WHERE p.sheet_id = ? ORDER BY a.id", from)) {
            jdbc.update("INSERT INTO person_alias (person_id, sheet_id, alias) SELECT ?, ?, alias FROM person_alias"
                    + " WHERE id = ?", people.get(owner("person_alias", id)), to, id);
        }
        jdbc.query("SELECT pp.person_id, pp.patron_id FROM person_patron pp JOIN person p ON p.id = pp.person_id"
                + " WHERE p.sheet_id = ? ORDER BY pp.named_seq", rs -> {
                    Long person = people.get(rs.getLong(1));
                    Long patron = people.get(rs.getLong(2));
                    if (person != null && patron != null) {
                        jdbc.update("INSERT INTO person_patron (person_id, patron_id) VALUES (?, ?)", person, patron);
                    }
                }, from);

        // pools and their members (a member may be a person or another pool)
        Map<Long, Long> pools = new HashMap<>();
        for (Long id : ids("SELECT id FROM pool WHERE sheet_id = ? ORDER BY id", from)) {
            pools.put(id, insertCopy("INSERT INTO pool (sheet_id, name) SELECT ?, name FROM pool WHERE id = ?", to, id));
        }
        record Member(long id, long pool, Long person, Long memberPool) {}
        List<Member> members = jdbc.query("SELECT m.id, m.pool_id, m.person_id, m.member_pool_id FROM pool_member m"
                + " JOIN pool o ON o.id = m.pool_id WHERE o.sheet_id = ? ORDER BY m.id",
                (rs, i) -> new Member(rs.getLong(1), rs.getLong(2), rs.getObject(3, Long.class),
                        rs.getObject(4, Long.class)), from);
        for (Member m : members) {
            jdbc.update("INSERT INTO pool_member (pool_id, person_id, member_pool_id, share_cents, from_date, to_date)"
                    + " SELECT ?, ?, ?, share_cents, from_date, to_date FROM pool_member WHERE id = ?",
                    pools.get(m.pool()), m.person() == null ? null : people.get(m.person()),
                    m.memberPool() == null ? null : pools.get(m.memberPool()), m.id());
        }

        // crews, their leads and members
        Map<Long, Long> crews = new HashMap<>();
        for (Long id : ids("SELECT id FROM crew WHERE sheet_id = ? ORDER BY id", from)) {
            Long lead = jdbc.queryForObject("SELECT lead_id FROM crew WHERE id = ?", Long.class, id);
            if (lead != null && people.get(lead) == null) continue;
            crews.put(id, insertCopy("INSERT INTO crew (sheet_id, name, lead_id) SELECT ?, name, ? FROM crew WHERE id = ?",
                    to, lead == null ? null : people.get(lead), id));
        }
        jdbc.query("SELECT m.crew_id, m.person_id FROM crew_member m JOIN crew c ON c.id = m.crew_id"
                + " WHERE c.sheet_id = ? ORDER BY m.id", rs -> {
                    Long crew = crews.get(rs.getLong(1));
                    Long person = people.get(rs.getLong(2));
                    if (crew != null && person != null) {
                        jdbc.update("INSERT INTO crew_member (crew_id, person_id) VALUES (?, ?)", crew, person);
                    }
                }, from);

        // periods, all open
        for (Long id : ids("SELECT id FROM period WHERE sheet_id = ? ORDER BY id", from)) {
            jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, closed, closed_total, soft, claim_cap)"
                    + " SELECT ?, name, from_date, to_date, FALSE, NULL, FALSE, claim_cap FROM period WHERE id = ?", to, id);
        }

        // claims: person by person in list order, each person's in the order they are listed (oldest first)
        record Copied(long newId, String label, LocalDate openedOn) {}
        List<Copied> copied = new ArrayList<>();
        Map<Long, Long> claimIds = new HashMap<>();
        long listOrder = 0;
        record Original(long id, long person, String label, LocalDate openedOn) {}
        List<Original> originals = jdbc.query("SELECT c.id, c.person_id, c.claim_label, c.claim_date,"
                + " (SELECT MIN(l.on_date) FROM claim_log l WHERE l.sheet_id = c.sheet_id AND l.claim_id = c.id"
                + " AND l.status = 'OPEN') AS opened_on"
                + " FROM claim c JOIN person p ON p.id = c.person_id WHERE c.sheet_id = ?"
                + " ORDER BY p.list_position, p.id, c.list_order, c.id",
                (rs, i) -> new Original(rs.getLong("id"), rs.getLong("person_id"), rs.getString("claim_label"),
                        rs.getDate("opened_on") != null ? rs.getDate("opened_on").toLocalDate()
                                : rs.getDate("claim_date").toLocalDate()), from);
        for (Original o : originals) {
            Long person = people.get(o.person());
            if (person == null) continue;
            long newId = insertCopy("INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, status,"
                    + " claim_number, settled_due_cents, opened_by, stated, stated_due_cents, claim_label, corrects_label,"
                    + " list_order, due_by, deferred_until, proofs, proofs_photo, split_from, late_entry, reminded_on, ref, tags,"
                    + " void_reason, edited_by, settle_batch, terms, added_mark, escalated, waived, held, due_by_set)"
                    + " SELECT ?, ?, amount_cents, claim_date, note, status, NULL, settled_due_cents, opened_by, FALSE,"
                    + " NULL, NULL, corrects_label, " + (++listOrder) + ", due_by, deferred_until, proofs, proofs_photo, split_from,"
                    + " late_entry, reminded_on, ref, tags, void_reason, edited_by, settle_batch, terms,"
                    + " COALESCE(added_mark, id), escalated, waived, held, due_by_set FROM claim WHERE id = ?", to, person, o.id());
            for (Long log : ids("SELECT id FROM claim_log WHERE sheet_id = ? AND claim_id = " + o.id() + " ORDER BY id",
                    from)) {
                jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, on_date, due_cents)"
                        + " SELECT ?, ?, status, by_user, on_date, due_cents FROM claim_log WHERE id = ?", to, newId, log);
            }
            for (Long comment : ids("SELECT id FROM claim_comment WHERE sheet_id = ? AND claim_id = " + o.id()
                    + " ORDER BY id", from)) {
                jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, on_date, text)"
                        + " SELECT ?, ?, by_user, on_date, text FROM claim_comment WHERE id = ?", to, newId, comment);
            }
            jdbc.update("INSERT INTO claim_line (claim_id, label, qty, unit_cents)"
                    + " SELECT ?, label, qty, unit_cents FROM claim_line WHERE claim_id = ? ORDER BY id", newId, o.id());
            copied.add(new Copied(newId, o.label(), o.openedOn()));
            claimIds.put(o.id(), newId);
        }

        // plans, in the order they were added, with the dates they have made claims for (the copied claims)
        for (Long id : ids("SELECT id FROM plan WHERE sheet_id = ? ORDER BY id", from)) {
            Long person = people.get(owner("plan", id));
            if (person == null) continue;
            long newPlan = insertCopy("INSERT INTO plan (sheet_id, person_id, amount_cents, start_date, every_days, end_date, month_day)"
                    + " SELECT ?, ?, amount_cents, start_date, every_days, end_date, month_day FROM plan WHERE id = ?", to, person, id);
            jdbc.query("SELECT claim_date, claim_id FROM plan_claim WHERE plan_id = ? ORDER BY claim_date", rs -> {
                Long claim = claimIds.get(rs.getLong(2));
                jdbc.update("INSERT INTO plan_claim (plan_id, claim_date, claim_id) VALUES (?, ?, ?)", newPlan,
                        rs.getDate(1), claim == null ? 0L : claim);
            }, id);
        }

        // numbers given afresh by the clone's own numbering, in the order the originals were opened
        Map<String, String> labels = new HashMap<>();
        copied.stream().filter(c -> c.label() != null)
                .sorted(Comparator.comparing(Copied::openedOn).thenComparingLong(Copied::newId))
                .forEach(c -> labels.put(c.label(), numbering.next(claims.find(to, c.newId()))));
        record Refs(long id, String corrects, String splitFrom) {}
        for (Refs r : jdbc.query("SELECT id, corrects_label, split_from FROM claim WHERE sheet_id = ?"
                + " AND (corrects_label IS NOT NULL OR split_from IS NOT NULL)",
                (rs, i) -> new Refs(rs.getLong(1), rs.getString(2), rs.getString(3)), to)) {
            jdbc.update("UPDATE claim SET corrects_label = ?, split_from = ? WHERE id = ?",
                    r.corrects() == null ? null : labels.getOrDefault(r.corrects(), r.corrects()),
                    r.splitFrom() == null ? null : labels.getOrDefault(r.splitFrom(), r.splitFrom()), r.id());
        }
    }

    /** The ids a query on the sheet gives, in its order. */
    private List<Long> ids(String sql, String sheetId) {
        return jdbc.queryForList(sql, Long.class, sheetId);
    }

    /** The person a row of a per-person table belongs to. */
    private long owner(String table, long id) {
        return jdbc.queryForObject("SELECT person_id FROM " + table + " WHERE id = ?", Long.class, id);
    }

    /** Runs an INSERT ... SELECT copying one row; gives back the id the copy took. */
    private long insertCopy(String insert, Object... args) {
        return jdbc.queryForObject("SELECT id FROM FINAL TABLE (" + insert + ")", Long.class, args);
    }
}
