package net.officefloor.hq.app.sheet;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * The merges of people of a sheet into others (see {@link ApplyMerge}), kept so the last merge into a person can be
 * undone (see {@link ApplyMergeUndo}): what the merged person had of their own before the merge is saved with it.
 */
@Repository
public class PersonMergeRepository {

    /** The merged person's own rows saved with a merge, the person's first; the rest restored after it in order. */
    private static final List<String> OWN_TABLES = List.of("person", "person_grade", "person_terms",
            "person_retirement", "person_snapshot", "person_hold", "person_watch");

    /** A merge as recorded. */
    public record Merge(long id, long fromId, long intoId, String by, LocalDate on, String fromName,
            boolean nameAliased, List<Long> claims, List<String> aliases, List<Map<String, Object>>[] saved,
            boolean undone) {
    }

    private final JdbcTemplate jdbc;

    public PersonMergeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Record a merge of a person of the sheet into another, made by {@code by} on {@code on}, before it is made: saves
     * the person's own rows, the ids of their claims and their aliases, and whether their name will join the other's
     * aliases.
     */
    public void record(String sheetId, long fromId, long intoId, String by, LocalDate on, String fromName,
            boolean nameAliased) {
        List<Long> claims = jdbc.queryForList("SELECT id FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                Long.class, sheetId, fromId);
        ArrayList<String> aliases = new ArrayList<>(jdbc.queryForList(
                "SELECT alias FROM person_alias WHERE sheet_id = ? AND person_id = ? ORDER BY id", String.class,
                sheetId, fromId));
        ArrayList<ArrayList<LinkedHashMap<String, Object>>> saved = new ArrayList<>();
        for (String table : OWN_TABLES) {
            String where = "person".equals(table) ? "id = ?" : "person_id = ?";
            ArrayList<LinkedHashMap<String, Object>> rows = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT * FROM " + table + " WHERE sheet_id = ? AND " + where, sheetId, fromId)) {
                rows.add(new LinkedHashMap<>(row));
            }
            saved.add(rows);
        }
        jdbc.update("INSERT INTO person_merge (sheet_id, from_id, into_id, merged_by, merged_on, from_name,"
                + " name_aliased, claims, aliases, saved) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", sheetId, fromId,
                intoId, by, Date.valueOf(on), fromName, nameAliased,
                claims.stream().map(String::valueOf).collect(Collectors.joining(",")), serialize(aliases),
                serialize(saved));
    }

    /** The last merge into a person of the sheet (undone or not); null when none was ever made into them. */
    @SuppressWarnings("unchecked")
    public Merge lastInto(String sheetId, long intoId) {
        List<Merge> merges = jdbc.query("SELECT * FROM person_merge WHERE sheet_id = ? AND into_id = ?"
                + " ORDER BY id DESC LIMIT 1", (rs, n) -> {
                    String claims = rs.getString("claims");
                    List<Long> ids = claims.isEmpty() ? List.of()
                            : Arrays.stream(claims.split(",")).map(Long::valueOf).toList();
                    List<List<Map<String, Object>>> saved = (List<List<Map<String, Object>>>) deserialize(
                            rs.getString("saved"));
                    return new Merge(rs.getLong("id"), rs.getLong("from_id"), rs.getLong("into_id"),
                            rs.getString("merged_by"), rs.getDate("merged_on").toLocalDate(),
                            rs.getString("from_name"), rs.getBoolean("name_aliased"), ids,
                            (List<String>) deserialize(rs.getString("aliases")), saved.toArray(new List[0]),
                            rs.getBoolean("undone"));
                }, sheetId, intoId);
        return merges.isEmpty() ? null : merges.get(0);
    }

    /**
     * Undo a merge: the merged person is back (last in the list) with their own rows as saved, the claims that came
     * from them and are still the other's, and their aliases (taken back from the other, with the alias their name
     * became). Everything else the merge did stays.
     */
    public void undo(String sheetId, Merge merge) {
        for (int i = 0; i < OWN_TABLES.size(); i++) {
            String table = OWN_TABLES.get(i);
            Set<String> generated = generatedColumns(table);
            for (Map<String, Object> row : merge.saved()[i]) {
                List<String> columns = new ArrayList<>();
                List<Object> values = new ArrayList<>();
                row.forEach((column, value) -> {
                    if (!generated.contains(column.toUpperCase())) {
                        columns.add(column);
                        values.add(value);
                    }
                });
                jdbc.update("INSERT INTO " + table + " (" + String.join(", ", columns) + ") VALUES ("
                        + columns.stream().map(c -> "?").collect(Collectors.joining(", ")) + ")", values.toArray());
            }
        }
        jdbc.update("UPDATE person SET list_position = (SELECT COALESCE(MAX(COALESCE(p.list_position, p.id)), 0) + 1"
                + " FROM person p WHERE p.sheet_id = ? AND p.id <> ?) WHERE id = ? AND sheet_id = ?", sheetId,
                merge.fromId(), merge.fromId(), sheetId);
        for (long claimId : merge.claims()) {
            jdbc.update("UPDATE claim SET person_id = ? WHERE id = ? AND sheet_id = ? AND person_id = ?",
                    merge.fromId(), claimId, sheetId, merge.intoId());
        }
        for (String alias : merge.aliases()) {
            jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND alias = ?",
                    merge.fromId(), sheetId, merge.intoId(), alias);
        }
        if (merge.nameAliased()) {
            jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ? AND alias = ?", sheetId,
                    merge.intoId(), merge.fromName());
        }
        jdbc.update("UPDATE person_merge SET undone = TRUE WHERE id = ?", merge.id());
        jdbc.update("UPDATE person SET version = version + 1 WHERE id = ? AND sheet_id = ?", merge.intoId(), sheetId);
    }

    /** Whether, but for the alias the merged person's name became, their name is now another's name or alias. */
    public boolean nameTaken(String sheetId, Merge merge) {
        Integer names = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?)",
                Integer.class, sheetId, merge.fromName());
        Integer aliases = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ?"
                + " AND alias_key = LOWER(?) AND NOT (? AND person_id = ? AND alias = ?)", Integer.class, sheetId,
                merge.fromName(), merge.nameAliased(), merge.intoId(), merge.fromName());
        return (names != null && names > 0) || (aliases != null && aliases > 0);
    }

    private Set<String> generatedColumns(String table) {
        return Set.copyOf(jdbc.queryForList("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = ?"
                + " AND IS_GENERATED = 'ALWAYS'", String.class, table.toUpperCase()));
    }

    private static String serialize(Serializable value) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        } catch (IOException e) {
            throw new IllegalStateException("Could not save the merge", e);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    private static Object deserialize(String value) {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(value)))) {
            return in.readObject();
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException("Could not read the merge", e);
        }
    }
}
