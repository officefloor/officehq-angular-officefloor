package net.officefloor.hq.app.sheet;

import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimTransition;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/**
 * Copies a sheet to another, never used, id. The clone gets the sheet's today, settings, roles, rates, holidays, void
 * reasons, templates and tags; its people with their grades, terms, contacts, aliases, holds, retirements and patrons;
 * its pools and periods (all open); and its claims with status, frozen figures, dates, notes, tags, comments, lines and logs.
 * Numbered claims are numbered afresh by the clone's own numbering, in the order the originals were opened (the sheet's
 * today when each was opened, then the order they are added to the clone: people in list order, each person's claims
 * oldest first). Statements, statement bindings, closed-period figures, locks, settle batches, delegations, watches
 * and row history are not copied.
 */
@Repository
public class SheetCloner {

    private final JdbcTemplate jdbc;
    private final ClaimRepository claims;
    private final PeriodRepository periods;
    private final SettingsRepository settings;
    private final SheetRepository sheets;

    public SheetCloner(JdbcTemplate jdbc, ClaimRepository claims, PeriodRepository periods, SettingsRepository settings,
            SheetRepository sheets) {
        this.jdbc = jdbc;
        this.claims = claims;
        this.periods = periods;
        this.settings = settings;
        this.sheets = sheets;
    }

    /** Clone {@code from} to {@code to}; false (nothing written) when {@code to} is already in use. */
    public boolean cloneSheet(String from, String to, String user) {
        if (sheets.find(to).isPresent()) {
            return false;
        }
        try {
            copy("sheet", "id = ?", List.of(from), "id", Map.of(
                    "ID", r -> to,
                    "CLONED_FROM", r -> from,
                    "CREATED_BY", r -> user,
                    "ARCHIVED", r -> false,
                    "LAST_CLAIM_NUMBER", r -> 0L,
                    "LAST_SETTLE_BATCH", r -> 0), Set.of("CREATED_AT"));
        } catch (DuplicateKeyException taken) {
            return false;
        }
        Map<String, Function<Map<String, Object>, Object>> onSheet = Map.of("SHEET_ID", r -> to);
        for (String table : List.of("sheet_setting", "sheet_setting_dated", "policy_version", "sheet_role", "rate", "sheet_holiday", "sheet_retired_grade", "sheet_grade",
                "sheet_void_reason", "claim_template", "sheet_tag")) {
            copy(table, "sheet_id = ?", List.of(from), orderOf(table), onSheet, Set.of());
        }
        copy("period", "sheet_id = ?", List.of(from), "from_date, name", Map.of(
                "SHEET_ID", r -> to,
                "CLOSED", r -> false,
                "CLOSED_TOTAL", r -> null,
                "SOFT_CLOSED", r -> false), Set.of());

        // People, in list order, with what belongs to them.
        Map<Long, Long> people = copy("person", "sheet_id = ?", List.of(from), "position, id", Map.of(
                "SHEET_ID", r -> to,
                "STATEMENT_COUNT", r -> 0,
                "STATED_TOTAL", r -> null,
                "STATEMENT_DATE", r -> null), Set.of());
        String ofPeople = "person_id IN (SELECT id FROM person WHERE sheet_id = ?)";
        Function<Map<String, Object>, Object> person = r -> people.get(number(r.get("PERSON_ID")));
        copy("person_grade", ofPeople, List.of(from), "person_id, from_date", Map.of("PERSON_ID", person), Set.of());
        copy("person_terms", ofPeople, List.of(from), "person_id, from_date", Map.of("PERSON_ID", person), Set.of());
        copy("person_hold", ofPeople, List.of(from), "id", Map.of("PERSON_ID", person), Set.of());
        copy("person_retirement", ofPeople, List.of(from), "id", Map.of("PERSON_ID", person), Set.of());
        copy("person_alias", "sheet_id = ?", List.of(from), "person_id, alias_key",
                Map.of("SHEET_ID", r -> to, "PERSON_ID", person), Set.of());
        copy("person_patron", ofPeople, List.of(from), "named", Map.of("PERSON_ID", person,
                "PATRON_ID", r -> people.get(number(r.get("PATRON_ID")))), Set.of());

        copy("pool", "sheet_id = ?", List.of(from), "position", onSheet, Set.of());
        copy("pool_member", "sheet_id = ?", List.of(from), "position",
                Map.of("SHEET_ID", r -> to, "PERSON_ID", person), Set.of());
        copy("pool_member_pool", "sheet_id = ?", List.of(from), "position", onSheet, Set.of());
        copy("crew", "sheet_id = ?", List.of(from), "position", Map.of("SHEET_ID", r -> to,
                "LEAD_PERSON_ID", r -> people.get(number(r.get("LEAD_PERSON_ID")))), Set.of());
        copy("crew_member", "sheet_id = ?", List.of(from), "position",
                Map.of("SHEET_ID", r -> to, "PERSON_ID", person), Set.of());

        // Claims, in the order they are listed (so the clone lists them the same way), unnumbered for now.
        Map<Long, Long> claimIds = new HashMap<>();
        claimIds.putAll(copy("claim", "sheet_id = ?", List.of(from), "listed, id", Map.of(
                "SHEET_ID", r -> to,
                "PERSON_ID", person,
                "CLAIM_NUMBER", r -> null,
                "STATED", r -> false,
                "STATED_DUE", r -> null,
                "LOCKED_BY", r -> null,
                "SETTLE_BATCH", r -> null), Set.of()));
        String ofClaims = "claim_id IN (SELECT id FROM claim WHERE sheet_id = ?)";
        Function<Map<String, Object>, Object> claim = r -> claimIds.get(number(r.get("CLAIM_ID")));
        copy("claim_log", ofClaims, List.of(from), "id", Map.of("CLAIM_ID", claim), Set.of());
        copy("claim_comment", ofClaims, List.of(from), "id", Map.of("CLAIM_ID", claim), Set.of());
        copy("claim_line", ofClaims, List.of(from), "id", Map.of("CLAIM_ID", claim), Set.of());

        renumber(from, to, people, claimIds);
        return true;
    }

    private record Numbered(long id, String number, LocalDate opened, long position, LocalDate periodDate) {
    }

    /** Number the clone's claims afresh, in the order the originals were opened, and remap the numbers they name. */
    private void renumber(String from, String to, Map<Long, Long> people, Map<Long, Long> claimIds) {
        List<Numbered> numbered = new ArrayList<>(jdbc.query("SELECT c.id, c.claim_number, p.position,"
                + " COALESCE(c.due_by, c.claim_date) AS period_date,"
                + " COALESCE((SELECT l.log_date FROM claim_log l WHERE l.claim_id = c.id AND l.status = 'OPEN'"
                + " ORDER BY l.id LIMIT 1), c.claim_date) AS opened"
                + " FROM claim c JOIN person p ON p.id = c.person_id"
                + " WHERE c.sheet_id = ? AND c.claim_number IS NOT NULL",
                (rs, n) -> new Numbered(rs.getLong("id"), rs.getString("claim_number"),
                        rs.getObject("opened", LocalDate.class), rs.getLong("position"),
                        rs.getObject("period_date", LocalDate.class)), from));
        numbered.sort(Comparator.comparing(Numbered::opened, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparingLong(Numbered::position).thenComparingLong(Numbered::id));
        Map<String, String> numbers = new HashMap<>();
        for (Numbered c : numbered) {
            long id = claimIds.get(c.id());
            ClaimTransition.assignNumber(to, id, c.periodDate(), claims, periods, settings, sheets);
            claims.find(to, id).ifPresent(now -> numbers.put(c.number(), now.number()));
        }
        var rows = jdbc.queryForList("SELECT id, corrects, split_from FROM claim WHERE sheet_id = ?"
                + " AND (corrects IS NOT NULL OR split_from IS NOT NULL)", to);
        for (var r : rows) {
            String corrects = (String) r.get("CORRECTS");
            String splitFrom = (String) r.get("SPLIT_FROM");
            jdbc.update("UPDATE claim SET corrects = ?, split_from = ? WHERE id = ?",
                    corrects == null ? null : numbers.getOrDefault(corrects, corrects),
                    splitFrom == null ? null : numbers.getOrDefault(splitFrom, splitFrom), r.get("ID"));
        }
    }

    private static String orderOf(String table) {
        return switch (table) {
            case "sheet_void_reason", "claim_template", "sheet_grade" -> "position";
            case "rate" -> "grade, from_key";
            case "policy_version" -> "version_no";
            default -> "1";
        };
    }

    private record Column(String name, boolean identity) {
    }

    /** The table's columns that are written on insert: not computed, and not taking the next value of a sequence. */
    private List<Column> columns(String table) {
        List<Column> out = new ArrayList<>();
        jdbc.query("SELECT column_name, is_identity, is_generated, column_default FROM information_schema.columns"
                + " WHERE table_schema = 'PUBLIC' AND table_name = ? ORDER BY ordinal_position", rs -> {
                    String generated = rs.getString("is_generated");
                    String def = rs.getString("column_default");
                    if ("ALWAYS".equalsIgnoreCase(generated)) return;
                    if (def != null && def.toUpperCase(Locale.ROOT).contains("NEXT VALUE")) return;
                    out.add(new Column(rs.getString("column_name"), "YES".equalsIgnoreCase(rs.getString("is_identity"))));
                }, table.toUpperCase(Locale.ROOT));
        return out;
    }

    /**
     * Copy the table's rows matching {@code where}, in {@code order}, overriding the named columns and leaving out
     * {@code skip} (they take their defaults). Returns each copied row's old id to its new id when the table has an
     * identity id.
     */
    private Map<Long, Long> copy(String table, String where, List<Object> args, String order,
            Map<String, Function<Map<String, Object>, Object>> overrides, Set<String> skip) {
        List<Column> cols = columns(table);
        Column identity = cols.stream().filter(Column::identity).findFirst().orElse(null);
        List<String> written = cols.stream().filter(c -> !c.identity() && !skip.contains(c.name()))
                .map(Column::name).toList();
        String sql = "INSERT INTO " + table + " (" + String.join(", ", written) + ") VALUES ("
                + String.join(", ", written.stream().map(c -> "?").toList()) + ")";
        Map<Long, Long> ids = new LinkedHashMap<>();
        for (Map<String, Object> row : jdbc.queryForList(
                "SELECT * FROM " + table + " WHERE " + where + " ORDER BY " + order, args.toArray())) {
            Object[] values = new Object[written.size()];
            for (int i = 0; i < written.size(); i++) {
                String c = written.get(i);
                values[i] = overrides.containsKey(c) ? overrides.get(c).apply(row) : row.get(c);
            }
            if (identity == null) {
                jdbc.update(sql, values);
                continue;
            }
            GeneratedKeyHolder keys = new GeneratedKeyHolder();
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, new String[] { identity.name() });
                for (int i = 0; i < values.length; i++) {
                    ps.setObject(i + 1, values[i]);
                }
                return ps;
            }, keys);
            ids.put(number(row.get(identity.name())), keys.getKey().longValue());
        }
        return ids;
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
