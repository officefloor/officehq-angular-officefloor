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

    private static final String COLUMNS = "id, name, grade, version, statement_count, stated_total, statement_date, retired_from, held";

    private static Person row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        java.math.BigDecimal total = rs.getBigDecimal(6);
        java.sql.Date date = rs.getDate(7);
        java.sql.Date retired = rs.getDate(8);
        return new Person(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4), rs.getLong(5),
                total == null ? null : total.setScale(2).toPlainString(),
                date == null ? null : date.toLocalDate().toString(),
                retired == null ? null : retired.toLocalDate().toString(), rs.getBoolean(9));
    }

    public List<Person> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? ORDER BY id", PersonStore::row,
                sheetId);
    }

    /** One person on the sheet as stored now; null when there is no such person. */
    public Person find(String sheetId, long id) {
        List<Person> found = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ?",
                PersonStore::row, sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The person on the sheet with this name (compared trimmed, without regard to case); null when none. */
    public Person findByName(String sheetId, String name) {
        List<Person> found = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND name_key = ?",
                PersonStore::row, sheetId, nameKey(name));
        return found.isEmpty() ? null : found.get(0);
    }

    public static final String NO_PERSON = "No such person on this sheet.";

    static final String CLAIM_AFTER_RETIREMENT = "This person is retired from %s: a claim cannot be dated after that.";

    /**
     * Retire a person on the sheet from a date (a person with a date set counts as retired, whatever
     * the date); null when there is no such person.
     */
    public Person retire(String sheetId, long id, java.time.LocalDate from) {
        int n = jdbc.update("UPDATE person SET retired_from = ?, version = version + 1 WHERE id = ? AND sheet_id = ?",
                java.sql.Date.valueOf(from), id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /**
     * Put a person on hold, or take them off hold (the opposite of what is stored now); null when
     * there is no such person.
     */
    public Person toggleHold(String sheetId, long id) {
        int n = jdbc.update("UPDATE person SET held = NOT held, version = version + 1 WHERE id = ? AND sheet_id = ?",
                id, sheetId);
        return n == 0 ? null : find(sheetId, id);
    }

    /** Refuse a claim for the person dated after the date they are retired from. */
    public void refuseIfRetiredBefore(String sheetId, long personId, java.time.LocalDate date)
            throws InvalidSheetRequestException {
        List<java.sql.Date> found = jdbc.query("SELECT retired_from FROM person WHERE sheet_id = ? AND id = ?",
                (rs, i) -> rs.getDate(1), sheetId, personId);
        if (found.isEmpty() || found.get(0) == null) {
            return;
        }
        java.time.LocalDate from = found.get(0).toLocalDate();
        if (date.isAfter(from)) {
            throw new InvalidSheetRequestException(String.format(CLAIM_AFTER_RETIREMENT, from));
        }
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
        return new Person(keys.getKey().longValue(), fields.name(), fields.grade(), 1, 0, null, null, null, false);
    }

    /**
     * Change a person on the sheet; null when the sheet has no such person. When the fields carry a
     * version, the change is made only if the person is still at that version; otherwise nothing is
     * written and the person as stored now is reported.
     */
    public Person update(String sheetId, long id, PersonFields fields)
            throws InvalidSheetRequestException, PersonConflictException {
        String key = nameKey(fields.name());
        Person current = find(sheetId, id);
        if (current == null) {
            return null;
        }
        if (fields.version() != null && fields.version() != current.version()) {
            throw new PersonConflictException(current);
        }
        checkNameFree(sheetId, key, id);
        int n;
        try {
            n = jdbc.update("UPDATE person SET name = ?, name_key = ?, grade = ?, version = version + 1"
                    + " WHERE id = ? AND sheet_id = ? AND version = ?",
                    fields.name(), key, fields.grade(), id, sheetId, current.version());
        } catch (DuplicateKeyException e) {
            throw new InvalidSheetRequestException(NAME_TAKEN);
        }
        if (n == 0) {
            Person now = find(sheetId, id);
            if (now == null) {
                return null;
            }
            throw new PersonConflictException(now);
        }
        return new Person(id, fields.name(), fields.grade(), current.version() + 1, current.statementCount(),
                current.statedTotal(), current.statementDate(), current.retiredFrom(), current.held());
    }

    /**
     * Lock a person on the sheet for a statement and give them as stored now; null when there is no
     * such person.
     */
    public Person lockForStatement(String sheetId, long id) {
        List<Person> found = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ? FOR UPDATE",
                PersonStore::row, sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Record a statement taken for a person: one more, with its due-total (null = n/a) and date. */
    public Person recordStatement(String sheetId, Person person, java.math.BigDecimal dueTotal,
            java.time.LocalDate date) {
        jdbc.update("UPDATE person SET statement_count = statement_count + 1, stated_total = ?, statement_date = ?"
                + " WHERE id = ? AND sheet_id = ?", dueTotal, java.sql.Date.valueOf(date), person.id(), sheetId);
        return find(sheetId, person.id());
    }

    /** Remove every person (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM person");
    }
}
