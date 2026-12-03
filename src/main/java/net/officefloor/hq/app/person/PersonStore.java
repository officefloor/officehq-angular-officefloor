package net.officefloor.hq.app.person;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/**
 * The stored people, kept per sheet and listed in the order they were added. A name is unique on its
 * sheet, compared without regard to case (names are stored already trimmed).
 */
@Service
public class PersonStore {

    private final JdbcTemplate jdbc;

    public PersonStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Person> list(String sheetId) {
        return jdbc.query("SELECT id, name, grade FROM person WHERE sheet_id = ? ORDER BY id",
                (rs, i) -> new Person(rs.getLong(1), rs.getString(2), rs.getString(3)), sheetId);
    }

    static final String NAME_TAKEN = "That name is already in use on this sheet.";

    /** The form a name is compared in: trimmed and lower-cased. */
    static String nameKey(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    private void checkNameFree(String sheetId, String nameKey, Long exceptId) throws InvalidSheetRequestException {
        Integer n = exceptId == null
                ? jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = ?",
                        Integer.class, sheetId, nameKey)
                : jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = ? AND id <> ?",
                        Integer.class, sheetId, nameKey, exceptId);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException(NAME_TAKEN);
        }
    }

    public Person add(String sheetId, PersonFields fields) throws InvalidSheetRequestException {
        String key = nameKey(fields.name());
        checkNameFree(sheetId, key, null);
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO person (sheet_id, name, name_key, grade) VALUES (?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS);
                ps.setString(1, sheetId);
                ps.setString(2, fields.name());
                ps.setString(3, key);
                ps.setString(4, fields.grade());
                return ps;
            }, keys);
        } catch (DuplicateKeyException e) {
            throw new InvalidSheetRequestException(NAME_TAKEN);
        }
        return new Person(keys.getKey().longValue(), fields.name(), fields.grade());
    }

    /** Change a person on the sheet; null when the sheet has no such person. */
    public Person update(String sheetId, long id, PersonFields fields) throws InvalidSheetRequestException {
        String key = nameKey(fields.name());
        checkNameFree(sheetId, key, id);
        int n;
        try {
            n = jdbc.update("UPDATE person SET name = ?, name_key = ?, grade = ? WHERE id = ? AND sheet_id = ?",
                    fields.name(), key, fields.grade(), id, sheetId);
        } catch (DuplicateKeyException e) {
            throw new InvalidSheetRequestException(NAME_TAKEN);
        }
        return n == 0 ? null : new Person(id, fields.name(), fields.grade());
    }

    /** Remove every person (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM person");
    }
}
