package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/**
 * Clones a sheet to a never used id; the clone remembers it as its source (whose rates fill in
 * where neither the clone nor its parents has one in force). The clone gets the sheet's today, settings (and parent), roles, rates,
 * holidays, void reasons, templates, tags used, people (grades, terms, contacts, aliases, holds, retirements,
 * patrons, in the same list order), pools, crews, periods (all open, no fixed figures) and claims (status, frozen
 * figures, dates, notes, references, tags, proofs, logs, comments and void reasons). No statements are copied:
 * no claim is bound and every person's statement count starts at 0. Watches, delegations, claim locks and
 * as-of history are not copied. Each claim that had a number takes a new one by the clone's own numbering, in
 * the order the originals were opened (by the sheet's today when each was opened, then by the order they were
 * added to the clone); a correction or split naming a copied number names its new number.
 */
@Service
public class SheetCloner {

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;
    private final ClaimStore claims;
    private final AsOfHistory history;

    public SheetCloner(JdbcTemplate jdbc, SheetStore sheets, ClaimStore claims, AsOfHistory history) {
        this.jdbc = jdbc;
        this.sheets = sheets;
        this.claims = claims;
        this.history = history;
    }

    public void cloneTo(String from, String to) {
        // the sheet's own row: its today, parent and settle batch count; numbering starts afresh
        LocalDate today = sheets.today(from);
        sheets.today(to);
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), to);
        // the clone before its first change was empty, as every change to a sheet keeps it
        history.beforeChange(to);
        jdbc.update("UPDATE sheet SET parent = (SELECT s.parent FROM sheet s WHERE s.id = ?),"
                + " last_batch = (SELECT s.last_batch FROM sheet s WHERE s.id = ?), cloned_from = ? WHERE id = ?",
                from, from, from, to);

        copy("sheet_setting", "setting_key, setting_value", from, to);
        copy("sheet_setting_dated", "setting_key, from_date, setting_value", from, to);
        copy("sheet_setting_dated_history", "setting_key, from_date, setting_value, made_on", from, to);
        copy("policy_version", "version, setting_key, from_date, made_on, setting_value", from, to);
        copy("sheet_role", "user_name, role", from, to);
        copy("grade_rate", "grade, rate, from_date, to_date, version, forward_seq", from, to);
        copy("grade_rate_version", "grade, from_date, version, rate, to_date, forward_seq", from, to);
        copy("grade_rate_history", "grade, rate, from_date, to_date, made_on, forward_seq, withdrawn", from, to);
        copy("holiday", "holiday_date", from, to);
        copy("grade_retired", "grade", from, to);
        copy("grade_added", "grade", from, to);
        copy("void_reason", "reason, seq", from, to);
        copy("claim_template", "name, amount, note, seq", from, to);
        copy("claim_tag_used", "tag", from, to);
        copy("pool", "name, seq", from, to);
        copy("pool_sub", "pool, member_pool, share, seq, from_date, to_date", from, to);
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, cap) SELECT ?, name, from_date, to_date, cap"
                + " FROM period WHERE sheet_id = ?", to, from);

        Map<Long, Long> people = copyPeople(from, to);
        // a crew whose lead has left the sheet goes over without a lead
        jdbc.update("INSERT INTO crew (sheet_id, name, lead_id, seq) SELECT ?, name, NULL, seq FROM crew"
                + " WHERE sheet_id = ? AND lead_id IS NULL", to, from);
        for (Map.Entry<Long, Long> p : people.entrySet()) {
            jdbc.update("INSERT INTO pool_member (sheet_id, pool, person_id, share, seq, from_date, to_date)"
                    + " SELECT ?, pool, ?, share, seq, from_date, to_date FROM pool_member WHERE sheet_id = ? AND person_id = ?",
                    to, p.getValue(), from, p.getKey());
            jdbc.update("INSERT INTO crew (sheet_id, name, lead_id, seq)"
                    + " SELECT ?, name, ?, seq FROM crew WHERE sheet_id = ? AND lead_id = ?",
                    to, p.getValue(), from, p.getKey());
        }
        for (Map.Entry<Long, Long> p : people.entrySet()) {
            jdbc.update("INSERT INTO crew_member (sheet_id, crew, person_id, seq)"
                    + " SELECT ?, crew, ?, seq FROM crew_member WHERE sheet_id = ? AND person_id = ?",
                    to, p.getValue(), from, p.getKey());
        }
        copyClaims(from, to, people);
    }

    /** Copy the sheet's rows of a table (without an id of their own) to the clone. */
    private void copy(String table, String columns, String from, String to) {
        jdbc.update("INSERT INTO " + table + " (sheet_id, " + columns + ") SELECT ?, " + columns + " FROM " + table
                + " WHERE sheet_id = ?", to, from);
    }

    /** Insert one row copied by the select (its first parameter the clone's id); answers the new row's id. */
    private long insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, new String[] { "ID" });
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    /** Copy the people in list order; answers each original person's id mapped to the clone's. */
    private Map<Long, Long> copyPeople(String from, String to) {
        Map<Long, Long> ids = new java.util.LinkedHashMap<>();
        List<Long> order = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY list_pos, id",
                Long.class, from);
        for (long old : order) {
            long id = insert("INSERT INTO person (sheet_id, name, name_key, grade, version, retired_from, terms,"
                    + " added_on, retired_on, contact, origin, tags) SELECT ?, name, name_key, grade, version, retired_from,"
                    + " terms, added_on, retired_on, contact, origin, tags FROM person WHERE id = ? AND sheet_id = ?", to, old, from);
            ids.put(old, id);
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date) SELECT ?, ?, grade, from_date"
                    + " FROM person_grade WHERE sheet_id = ? AND person_id = ? ORDER BY id", to, id, from, old);
            jdbc.update("INSERT INTO person_grade_history (sheet_id, person_id, grade, from_date, made_on)"
                    + " SELECT ?, ?, grade, from_date, made_on FROM person_grade_history WHERE sheet_id = ? AND person_id = ?"
                    + " ORDER BY id", to, id, from, old);
            jdbc.update("INSERT INTO person_terms_dated (sheet_id, person_id, from_date, terms) SELECT ?, ?, from_date, terms"
                    + " FROM person_terms_dated WHERE sheet_id = ? AND person_id = ? ORDER BY from_date", to, id, from, old);
            jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date, made_on)"
                    + " SELECT ?, ?, from_date, to_date, made_on FROM person_hold WHERE sheet_id = ? AND person_id = ?"
                    + " ORDER BY id", to, id, from, old);
            jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date)"
                    + " SELECT ?, ?, from_date, to_date FROM person_retirement WHERE sheet_id = ? AND person_id = ?"
                    + " ORDER BY id", to, id, from, old);
            jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, alias_key)"
                    + " SELECT ?, ?, alias, alias_key FROM person_alias WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                    to, id, from, old);
        }
        // patrons, in the order they were named
        List<long[]> patrons = jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY named",
                (rs, i) -> new long[] { rs.getLong(1), rs.getLong(2) }, from);
        for (long[] p : patrons) {
            Long person = ids.get(p[0]);
            Long patron = ids.get(p[1]);
            if (person != null && patron != null) {
                jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id) VALUES (?, ?, ?)", to, person, patron);
            }
        }
        return ids;
    }

    private record Copied(long id, String number, LocalDate dueBy, LocalDate openedOn) {
    }

    /** Copy every claim, person by person in list order and each person's in the order added. */
    private void copyClaims(String from, String to, Map<Long, Long> people) {
        List<Copied> copied = new ArrayList<>();
        for (Map.Entry<Long, Long> p : people.entrySet()) {
            List<Long> olds = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY listed, id",
                    Long.class, from, p.getKey());
            for (long old : olds) {
                long id = insert("INSERT INTO claim (sheet_id, person_id, amount, claim_date, note, status, number,"
                        + " settled_due, opened_by, stated, stated_due, corrects, due_by, deferred_until, proofs, split_from,"
                        + " late_entry, reminded_on, ext_ref, tags, edited_by, settle_batch, due_terms, added_seq, waived, proof_photos, held, due_by_set)"
                        + " SELECT ?, ?, amount, claim_date, note, status, NULL, settled_due, opened_by, FALSE, NULL,"
                        + " corrects, due_by, deferred_until, proofs, split_from, late_entry, reminded_on, ext_ref, tags,"
                        + " edited_by, settle_batch, due_terms, added_seq, waived, proof_photos, held, due_by_set FROM claim WHERE id = ? AND sheet_id = ?",
                        to, p.getValue(), old, from);
                copied.addAll(jdbc.query("SELECT c.number, c.due_by, (SELECT MIN(l.log_date) FROM claim_log l"
                        + " WHERE l.sheet_id = c.sheet_id AND l.claim_id = c.id AND l.status = ?), c.claim_date"
                        + " FROM claim c WHERE c.id = ?",
                        (rs, i) -> new Copied(id, rs.getString(1), rs.getDate(2).toLocalDate(),
                                (rs.getDate(3) != null ? rs.getDate(3) : rs.getDate(4)).toLocalDate()),
                        ClaimStatus.OPEN, old));
                jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, log_date, due)"
                        + " SELECT ?, ?, status, by_user, log_date, due FROM claim_log WHERE sheet_id = ? AND claim_id = ?"
                        + " ORDER BY id", to, id, from, old);
                jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, comment_date, text)"
                        + " SELECT ?, ?, by_user, comment_date, text FROM claim_comment WHERE sheet_id = ? AND claim_id = ?"
                        + " ORDER BY id", to, id, from, old);
                jdbc.update("INSERT INTO claim_void_reason (sheet_id, claim_id, reason) SELECT ?, ?, reason"
                        + " FROM claim_void_reason WHERE sheet_id = ? AND claim_id = ?", to, id, from, old);
                for (Object[] share : jdbc.query("SELECT person_id, share FROM claim_share WHERE sheet_id = ? AND claim_id = ?"
                        + " ORDER BY id", (rs, i) -> new Object[] { rs.getLong(1), rs.getBigDecimal(2) }, from, old)) {
                    Long holder = people.get((Long) share[0]);
                    if (holder != null) {
                        jdbc.update("INSERT INTO claim_share (sheet_id, claim_id, person_id, share) VALUES (?, ?, ?, ?)",
                                to, id, holder, share[1]);
                    }
                }
                jdbc.update("INSERT INTO claim_line (sheet_id, claim_id, label, qty, unit)"
                        + " SELECT ?, ?, label, qty, unit FROM claim_line WHERE sheet_id = ? AND claim_id = ?"
                        + " ORDER BY id", to, id, from, old);
            }
        }
        // numbers given afresh by the clone's numbering, in the order the originals were opened, then added
        Map<String, String> numbers = new HashMap<>();
        copied.stream().filter(c -> c.number() != null)
                .sorted(Comparator.comparing(Copied::openedOn).thenComparingLong(Copied::id))
                .forEach(c -> {
                    String next = claims.numberFor(to, c.dueBy());
                    numbers.put(c.number(), next);
                    jdbc.update("UPDATE claim SET number = ? WHERE id = ?", next, c.id());
                });
        // a correction or split naming a copied number names its new number
        for (Copied c : copied) {
            jdbc.query("SELECT corrects, split_from FROM claim WHERE id = ?", rs -> {
                String corrects = rs.getString(1);
                String splitFrom = rs.getString(2);
                if (corrects != null || splitFrom != null) {
                    jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ?",
                            corrects == null ? null : numbers.getOrDefault(corrects, corrects),
                            splitFrom == null ? null : numbers.getOrDefault(splitFrom, splitFrom), c.id());
                }
            }, c.id());
        }
    }
}
