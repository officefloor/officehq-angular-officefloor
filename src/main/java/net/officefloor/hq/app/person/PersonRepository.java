package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the people on a sheet. */
@Repository
public class PersonRepository {

    private static final RowMapper<Person> ROW = (rs, n) -> new Person(rs.getLong("id"),
            rs.getString("sheet_id"), rs.getString("name"), rs.getString("grade"), rs.getLong("version"),
            rs.getInt("statement_count"), rs.getString("stated_total"),
            rs.getDate("statement_date") == null ? null : rs.getDate("statement_date").toLocalDate(),
            rs.getDate("retired_from") == null ? null : rs.getDate("retired_from").toLocalDate(),
            List.of(), List.of(), (Integer) rs.getObject("terms"), rs.getString("contact"), List.of(), rs.getString("tags"));

    private static final String COLUMNS = "id, sheet_id, name, grade, version, statement_count, stated_total, statement_date, retired_from, terms, contact, tags";

    private final JdbcTemplate jdbc;

    public PersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** Whether the grade is retired on the sheet. */
    /** Whether the grade is one of the sheet's grades. */
    public boolean gradeExists(String sheetId, String grade) {
        return net.officefloor.hq.app.grade.GradeRepository.exists(jdbc, sheetId, grade);
    }

    public boolean gradeRetired(String sheetId, String grade) {
        return net.officefloor.hq.app.grade.GradeRepository.isRetired(jdbc, sheetId, grade);
    }

    /** The people on the sheet, in list order (by position). */
    public List<Person> list(String sheetId) {
        List<Person> people = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? ORDER BY position, id", ROW,
                sheetId);
        if (people.isEmpty()) return people;
        Map<Long, List<PersonGrade>> grades = new HashMap<>();
        jdbc.query("SELECT person_id, grade, from_date FROM person_grade WHERE sheet_id = ? ORDER BY from_date NULLS FIRST",
                rs -> {
                    grades.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new PersonGrade(rs.getString(2),
                            rs.getObject(3, java.time.LocalDate.class)));
                }, sheetId);
        Map<Long, List<PersonHold>> holds = holdsBySheet(sheetId);
        Map<Long, List<PersonRetirement>> retirements = retirementsBySheet(sheetId);
        java.time.LocalDate today = today(sheetId);
        Map<Long, List<PersonTerms>> terms = termsBySheet(sheetId, null);
        return people.stream().map(p -> dated(p, grades.getOrDefault(p.id(), List.of()), today)
                .withTermsNow(Person.termsOn(p.terms(), terms.getOrDefault(p.id(), List.of()), today))
                .withHolds(holds.getOrDefault(p.id(), List.of()))
                .withRetirements(retirements.getOrDefault(p.id(), List.of()))).toList();
    }

    /**
     * The people on the sheet as they stood at the end of the last change made while the sheet's today
     * was on or before the date, in the order they were added: those added by then, with the names,
     * terms, grades, holds, retirement and statements they had then, the date standing in for the
     * sheet's today in the grade in force.
     */
    public List<Person> listAsOf(String sheetId, java.time.LocalDate date) {
        java.sql.Date d = java.sql.Date.valueOf(date);
        List<Person> people = new ArrayList<>(jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND added_on <= ?",
                ROW, sheetId, d));
        // those merged into another only after the date were still on the sheet then, as they stood when merged
        List<Person> merged = jdbc.query("SELECT " + COLUMNS + " FROM person_merged WHERE sheet_id = ? AND added_on <= ?"
                + " AND merged_on > ?", ROW, sheetId, d, d);
        java.util.Set<Long> mergedIds = new java.util.HashSet<>();
        for (Person m : merged) mergedIds.add(m.id());
        people.addAll(merged);
        Map<Long, Long> positions = new HashMap<>();
        jdbc.query("SELECT id, position FROM person WHERE sheet_id = ?", rs -> {
            positions.put(rs.getLong(1), rs.getLong(2));
        }, sheetId);
        jdbc.query("SELECT id, position FROM person_merged WHERE sheet_id = ?", rs -> {
            positions.putIfAbsent(rs.getLong(1), rs.getObject(2) == null ? rs.getLong(1) : rs.getLong(2));
        }, sheetId);
        people.sort(java.util.Comparator.comparingLong((Person p) -> positions.getOrDefault(p.id(), p.id()))
                .thenComparingLong(Person::id));
        if (people.isEmpty()) return people;
        Map<Long, Object[]> edits = new HashMap<>();
        java.util.Set<Long> edited = new java.util.HashSet<>();
        jdbc.query("SELECT person_id, name, terms, made_on, contact, tags FROM person_edit_log WHERE sheet_id = ? ORDER BY id", rs -> {
            long id = rs.getLong(1);
            edited.add(id);
            if (!rs.getDate(4).toLocalDate().isAfter(date)) edits.put(id, new Object[] { rs.getString(2), rs.getObject(3), rs.getString(5), rs.getString(6) });
        }, sheetId);
        Map<Long, Map<String, PersonGrade>> grades = new HashMap<>();
        jdbc.query("SELECT person_id, grade, from_date FROM person_grade_log WHERE sheet_id = ? AND made_on <= ? ORDER BY id", rs -> {
            java.time.LocalDate from = rs.getObject(3, java.time.LocalDate.class);
            grades.computeIfAbsent(rs.getLong(1), k -> new java.util.LinkedHashMap<>())
                    .put(String.valueOf(from), new PersonGrade(rs.getString(2), from));
        }, sheetId, d);
        Map<Long, List<PersonHold>> holds = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? AND made_on <= ? ORDER BY id", rs -> {
            holds.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new PersonHold(
                    rs.getObject(2, java.time.LocalDate.class), rs.getObject(3, java.time.LocalDate.class)));
        }, sheetId, d);
        Map<Long, java.time.LocalDate> retired = new HashMap<>();
        jdbc.query("SELECT person_id, retired_from FROM person_retire_log WHERE sheet_id = ? AND made_on <= ? ORDER BY id", rs -> {
            retired.put(rs.getLong(1), rs.getObject(2, java.time.LocalDate.class));
        }, sheetId, d);
        Map<Long, List<PersonRetirement>> past = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? AND made_on <= ? ORDER BY id", rs -> {
            past.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new PersonRetirement(
                    rs.getObject(2, java.time.LocalDate.class), rs.getObject(3, java.time.LocalDate.class)));
        }, sheetId, d);
        Map<Long, StatedEntry> stated = new HashMap<>();
        Map<Long, Integer> statedSeq = new HashMap<>();
        jdbc.query("SELECT person_id, seq, due_total, stated_on FROM person_statement_log WHERE sheet_id = ? AND made_on <= ?"
                + " AND (cancelled_on IS NULL OR cancelled_on > ?) ORDER BY id", rs -> {
                    long id = rs.getLong(1);
                    statedSeq.put(id, rs.getInt(2));
                    stated.put(id, new StatedEntry(rs.getString(3), rs.getObject(4, java.time.LocalDate.class)));
                }, sheetId, d, d);
        Map<Long, List<PersonTerms>> datedTerms = termsBySheet(sheetId, date);
        List<Person> out = new ArrayList<>();
        for (Person p : people) {
            String name = p.name();
            Integer terms = p.terms();
            String contact = p.contact();
            String tags = p.tags();
            if (edits.containsKey(p.id())) {
                name = (String) edits.get(p.id())[0];
                terms = (Integer) edits.get(p.id())[1];
                contact = (String) edits.get(p.id())[2];
                tags = (String) edits.get(p.id())[3];
            } else if (edited.contains(p.id())) {
                continue; // first saved after the date
            }
            List<PersonGrade> dated = new ArrayList<>(grades.getOrDefault(p.id(), Map.of()).values());
            dated.sort(java.util.Comparator.comparing(PersonGrade::from, java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder())));
            if (dated.isEmpty()) dated = mergedIds.contains(p.id()) ? List.of(new PersonGrade(p.grade(), null)) : grades(sheetId, p.id());
            String grade = Person.gradeOn(dated, date);
            StatedEntry st = stated.get(p.id());
            out.add(new Person(p.id(), sheetId, name, grade == null ? p.grade() : grade, p.version(),
                    st == null ? 0 : statedSeq.get(p.id()), st == null ? null : st.dueTotal(), st == null ? null : st.date(),
                    retired.get(p.id()), holds.getOrDefault(p.id(), List.of()), dated, terms, contact,
                    past.getOrDefault(p.id(), List.of()), tags,
                    Person.termsOn(terms, datedTerms.getOrDefault(p.id(), List.of()), date)));
        }
        return out;
    }

    /** Every person's patrons on the sheet named while its today was on or before the date. */
    public List<PatronLink> patronsAsOf(String sheetId, java.time.LocalDate date) {
        return jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? AND made_on <= ?"
                + " ORDER BY person_id, named_seq",
                (rs, n) -> new PatronLink(rs.getLong("person_id"), rs.getLong("patron_id")), sheetId, java.sql.Date.valueOf(date));
    }

    /** The person with their dated grades, and the grade in force on the sheet's today. */
    private Person withGrades(Person p) {
        List<PersonGrade> grades = grades(p.sheetId(), p.id());
        java.time.LocalDate today = today(p.sheetId());
        return dated(p, grades, today).withHolds(holds(p.sheetId(), p.id()))
                .withRetirements(retirements(p.sheetId(), p.id()))
                .withTermsNow(Person.termsOn(p.terms(), datedTerms(p.sheetId(), p.id()), today));
    }

    /** The person's dated terms, oldest first. */
    public List<PersonTerms> datedTerms(String sheetId, long personId) {
        return jdbc.query("SELECT terms, from_date FROM person_terms WHERE sheet_id = ? AND person_id = ? ORDER BY from_date",
                (rs, n) -> new PersonTerms((Integer) rs.getObject(1), rs.getObject(2, java.time.LocalDate.class)),
                sheetId, personId);
    }

    /** Every person's dated terms on the sheet, oldest first; with a date, only those recorded while the sheet's today was on or before it. */
    private Map<Long, List<PersonTerms>> termsBySheet(String sheetId, java.time.LocalDate madeBy) {
        Map<Long, List<PersonTerms>> out = new HashMap<>();
        jdbc.query("SELECT person_id, terms, from_date FROM person_terms WHERE sheet_id = ?"
                + (madeBy == null ? "" : " AND (made_on IS NULL OR made_on <= ?)") + " ORDER BY from_date", rs -> {
                    out.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new PersonTerms(
                            (Integer) rs.getObject(2), rs.getObject(3, java.time.LocalDate.class)));
                }, madeBy == null ? new Object[] { sheetId } : new Object[] { sheetId, java.sql.Date.valueOf(madeBy) });
        return out;
    }

    /**
     * Records the person's own terms (null for none) from the date on, keeping the others; terms already
     * recorded from the same date are replaced.
     */
    public void recordTerms(String sheetId, long personId, Integer terms, java.time.LocalDate from, String by) {
        int n = jdbc.update("UPDATE person_terms SET terms = ?, set_by = ?, made_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE sheet_id = ? AND person_id = ? AND from_date = ?", terms, by, sheetId, sheetId, personId, from);
        if (n == 0) {
            jdbc.update("INSERT INTO person_terms (sheet_id, person_id, terms, from_date, set_by, made_on)"
                    + " SELECT ?, ?, ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, personId, terms, from, by, sheetId);
        }
    }

    private static Person dated(Person p, List<PersonGrade> grades, java.time.LocalDate today) {
        String grade = Person.gradeOn(grades, today);
        return new Person(p.id(), p.sheetId(), p.name(), grade == null ? p.grade() : grade, p.version(),
                p.statementCount(), p.statedTotal(), p.statementDate(), p.retiredFrom(), p.holds(), grades, p.terms(), p.contact(), p.retirements(), p.tags());
    }

    /** The person's dated grades, oldest first (the one with no from-date first). */
    public List<PersonGrade> grades(String sheetId, long personId) {
        return jdbc.query("SELECT grade, from_date FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " ORDER BY from_date NULLS FIRST",
                (rs, n) -> new PersonGrade(rs.getString(1), rs.getObject(2, java.time.LocalDate.class)), sheetId,
                personId);
    }

    /**
     * Records the grade the person holds from the date (null for the beginning of time), keeping the
     * others; one already recorded from the same date is replaced.
     */
    public void recordGrade(String sheetId, long personId, String grade, java.time.LocalDate from, String by) {
        int n = jdbc.update("UPDATE person_grade SET grade = ?, set_by = ?, set_at = CURRENT_TIMESTAMP"
                + " WHERE sheet_id = ? AND person_id = ? AND from_date IS NOT DISTINCT FROM ?",
                grade, by, sheetId, personId, from);
        if (n == 0) {
            jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date, set_by) VALUES (?, ?, ?, ?, ?)",
                    sheetId, personId, grade, from, by);
        }
        jdbc.update("INSERT INTO person_grade_log (sheet_id, person_id, grade, from_date, made_on)"
                + " SELECT ?, ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, personId, grade, from, sheetId);
    }

    /**
     * Makes every grade record of the person on one grade the other, whatever its from-date (a retroactive
     * grade merge), logging each as recorded on the sheet's today.
     */
    public void regradeAll(String sheetId, long personId, String from, String into, String by) {
        List<java.time.LocalDate> dates = jdbc.query("SELECT from_date FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " AND grade = ? ORDER BY from_date NULLS FIRST", (rs, n) -> rs.getObject(1, java.time.LocalDate.class),
                sheetId, personId, from);
        for (java.time.LocalDate date : dates) recordGrade(sheetId, personId, into, date, by);
        jdbc.update("UPDATE person SET grade = ? WHERE sheet_id = ? AND id = ? AND grade = ?", into, sheetId, personId, from);
    }

    /**
     * Reads the person and locks their row until the transaction ends, so two statements of the same
     * person are taken one after the other.
     */
    public Optional<Person> findForUpdate(String sheetId, long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ? FOR UPDATE", ROW,
                sheetId, id).stream().findFirst().map(this::withGrades);
    }

    /** Records a statement taken of the person: one more taken, with its due-total and date. */
    public void recordStatement(Person person) {
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE sheet_id = ? AND id = ?",
                person.statementCount(), person.statedTotal(), java.sql.Date.valueOf(person.statementDate()),
                person.sheetId(), person.id());
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ? AND seq >= ?",
                person.sheetId(), person.id(), person.statementCount());
        jdbc.update("INSERT INTO person_statement (sheet_id, person_id, seq, due_total, stated_on) VALUES (?, ?, ?, ?, ?)",
                person.sheetId(), person.id(), person.statementCount(), person.statedTotal(),
                java.sql.Date.valueOf(person.statementDate()));
        cancelLogged(person.sheetId(), person.id(), person.statementCount());
        jdbc.update("INSERT INTO person_statement_log (sheet_id, person_id, seq, due_total, stated_on, made_on)"
                + " SELECT ?, ?, ?, ?, ?, today FROM sheet WHERE id = ?",
                person.sheetId(), person.id(), person.statementCount(), person.statedTotal(),
                java.sql.Date.valueOf(person.statementDate()), person.sheetId());
    }

    /** Marks the person's standing statements numbered from the number on as cancelled on the sheet's today. */
    private void cancelLogged(String sheetId, long personId, int fromSeq) {
        jdbc.update("UPDATE person_statement_log SET cancelled_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE sheet_id = ? AND person_id = ? AND seq >= ? AND cancelled_on IS NULL",
                sheetId, sheetId, personId, fromSeq);
    }

    /** Logs the name and terms the person is saved with now, as made on the sheet's today. */
    private void logEdit(String sheetId, long personId, String name, Integer terms, String contact, String tags) {
        jdbc.update("INSERT INTO person_edit_log (sheet_id, person_id, name, terms, made_on, contact, tags)"
                + " SELECT ?, ?, ?, ?, today, ?, ? FROM sheet WHERE id = ?", sheetId, personId, name, terms, contact, tags, sheetId);
        recordTags(sheetId, tags);
    }

    /** Keeps each of the tags (comma separated, null for none) among those ever used on the sheet. */
    private void recordTags(String sheetId, String tags) {
        if (tags == null) return;
        for (String tag : tags.split(",")) {
            jdbc.update("MERGE INTO sheet_tag (sheet_id, tag_name) KEY (sheet_id, tag_name) VALUES (?, ?)", sheetId, tag);
        }
    }

    /** A statement as kept in the history: its due-total (two decimals, or n/a) and date. */
    public record StatedEntry(String dueTotal, java.time.LocalDate date) {
    }

    /** The person's statement with the number (1 for the first taken); null when none is kept. */
    public StatedEntry statementAt(String sheetId, long personId, int seq) {
        if (seq <= 0) return null;
        return jdbc.query("SELECT due_total, stated_on FROM person_statement WHERE sheet_id = ? AND person_id = ? AND seq = ?",
                (rs, n) -> new StatedEntry(rs.getString("due_total"),
                        rs.getDate("stated_on") == null ? null : rs.getDate("stated_on").toLocalDate()),
                sheetId, personId, seq).stream().findFirst().orElse(null);
    }

    /**
     * Every person's statement lines, one per statement still standing, as "<statement date> <due-total>",
     * in the order taken (a statement taken as of an earlier date still listed after those taken before it), those a merge or transfer brought over
     * among them. When an as-of date is given, those standing at the end of the last change made while the
     * sheet's today was on or before it: as logged then, numbered up to the count the person had then.
     */
    public Map<Long, List<String>> statementLines(String sheetId, java.time.LocalDate asOf) {
        record Line(int seq, java.time.LocalDate date, String dueTotal) {
        }
        Map<Long, Map<Integer, Line>> kept = new HashMap<>();
        jdbc.query("SELECT person_id, seq, due_total, stated_on FROM person_statement WHERE sheet_id = ?", rs -> {
            int seq = rs.getInt(2);
            kept.computeIfAbsent(rs.getLong(1), k -> new HashMap<>())
                    .put(seq, new Line(seq, rs.getObject(4, java.time.LocalDate.class), rs.getString(3)));
        }, sheetId);
        Map<Long, Map<Integer, Line>> standing = kept;
        if (asOf != null) {
            java.sql.Date d = java.sql.Date.valueOf(asOf);
            Map<Long, Map<Integer, Line>> logged = new HashMap<>();
            Map<Long, Integer> counts = new HashMap<>();
            jdbc.query("SELECT person_id, seq, due_total, stated_on FROM person_statement_log WHERE sheet_id = ? AND made_on <= ?"
                    + " AND (cancelled_on IS NULL OR cancelled_on > ?) ORDER BY id", rs -> {
                        long id = rs.getLong(1);
                        int seq = rs.getInt(2);
                        counts.put(id, seq);
                        logged.computeIfAbsent(id, k -> new HashMap<>())
                                .put(seq, new Line(seq, rs.getObject(4, java.time.LocalDate.class), rs.getString(3)));
                    }, sheetId, d, d);
            standing = new HashMap<>();
            for (var e : counts.entrySet()) {
                Map<Integer, Line> lines = new HashMap<>();
                Map<Integer, Line> log = logged.getOrDefault(e.getKey(), Map.of());
                Map<Integer, Line> now = kept.getOrDefault(e.getKey(), Map.of());
                for (int seq = 1; seq <= e.getValue(); seq++) {
                    Line line = log.containsKey(seq) ? log.get(seq) : now.get(seq);
                    if (line != null) lines.put(seq, line);
                }
                standing.put(e.getKey(), lines);
            }
        }
        Map<Long, List<String>> out = new HashMap<>();
        for (var e : standing.entrySet()) {
            out.put(e.getKey(), e.getValue().values().stream()
                    .sorted(java.util.Comparator.comparingInt(Line::seq))
                    .map(l -> l.date() + " " + (l.dueTotal() == null ? "n/a" : l.dueTotal())).toList());
        }
        return out;
    }

    /** Cancels the person's statement with the number: drops it from the history and puts the one before it back. */
    public void cancelStatement(Person person, int cancelledSeq) {
        jdbc.update("DELETE FROM person_statement WHERE sheet_id = ? AND person_id = ? AND seq >= ?",
                person.sheetId(), person.id(), cancelledSeq);
        cancelLogged(person.sheetId(), person.id(), cancelledSeq);
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE sheet_id = ? AND id = ?",
                person.statementCount(), person.statedTotal(),
                person.statementDate() == null ? null : java.sql.Date.valueOf(person.statementDate()),
                person.sheetId(), person.id());
    }

    /** The sheet's today. */
    /** Stores the person's flag, replacing any earlier one. */
    public void flag(String sheetId, long personId, String reason, java.time.LocalDate until, String by) {
        jdbc.update("MERGE INTO person_flag (sheet_id, person_id, reason, until_date, set_by, set_at, made_on) KEY (sheet_id, person_id)"
                + " VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, (SELECT today FROM sheet WHERE id = ?))", sheetId, personId, reason, until, by,
                sheetId);
    }

    /** Stores the person's approver, replacing any earlier one; blank clears it. */
    public void setApprover(String sheetId, long personId, String approver, String by) {
        if (approver == null || approver.isBlank()) {
            jdbc.update("DELETE FROM person_approver WHERE sheet_id = ? AND person_id = ?", sheetId, personId);
            return;
        }
        jdbc.update("MERGE INTO person_approver (sheet_id, person_id, user_name, set_by, set_at, made_on) KEY (sheet_id, person_id)"
                + " VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, (SELECT today FROM sheet WHERE id = ?))", sheetId, personId, approver, by, sheetId);
    }

    /** The approvers of the sheet's people, by person id. */
    public java.util.Map<Long, String> approvers(String sheetId) {
        return approvers(sheetId, null);
    }

    /** The approvers of the sheet's people, by person id (those set by the date, when given). */
    public java.util.Map<Long, String> approvers(String sheetId, java.time.LocalDate asOf) {
        java.util.Map<Long, String> out = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, user_name, made_on FROM person_approver WHERE sheet_id = ?", rs -> {
            java.sql.Date made = rs.getDate(3);
            if (asOf != null && made != null && made.toLocalDate().isAfter(asOf)) return;
            out.put(rs.getLong(1), rs.getString(2));
        }, sheetId);
        return out;
    }

    /** The flags of the sheet's people as stored, by person id, in force or not. */
    public java.util.Map<Long, PersonFlag> flags(String sheetId) {
        return flags(sheetId, null);
    }

    /** The flags of the sheet's people as stored, by person id, in force or not (those set by the date, when given). */
    public java.util.Map<Long, PersonFlag> flags(String sheetId, java.time.LocalDate asOf) {
        java.util.Map<Long, PersonFlag> out = new java.util.HashMap<>();
        jdbc.query("SELECT person_id, reason, until_date, made_on FROM person_flag WHERE sheet_id = ?", rs -> {
            java.sql.Date made = rs.getDate(4);
            if (asOf != null && made != null && made.toLocalDate().isAfter(asOf)) return;
            out.put(rs.getLong(1), new PersonFlag(rs.getLong(1), rs.getString(2), rs.getObject(3, java.time.LocalDate.class)));
        }, sheetId);
        return out;
    }

    public java.time.LocalDate today(String sheetId) {
        return jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", java.sql.Date.class, sheetId).toLocalDate();
    }

    /**
     * Whether the grade has a rate in force on the date: the one whose from-date is the latest on or
     * before it (or none), unless its to-date is before the date.
     */
    public boolean hasRateOn(String sheetId, String grade, java.time.LocalDate date) {
        return grade != null && net.officefloor.hq.app.rate.RateRepository.inForce(jdbc, sheetId, grade, date).isPresent();
    }

    public Optional<Person> find(String sheetId, long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND id = ?", ROW,
                sheetId, id).stream().findFirst().map(this::withGrades);
    }

    /**
     * Whether the name is in use on the sheet, compared without regard to case: another person's name,
     * or anyone's alias (an alias shares the names' uniqueness).
     */
    public boolean nameTaken(String sheetId, String name, Long exceptId) {
        return nameOrAliasTaken(sheetId, name, exceptId);
    }

    /** Whether the text equals, without regard to case, the name of a person (other than the one excepted) or any alias on the sheet. */
    public boolean nameOrAliasTaken(String sheetId, String text, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?) AND id <> ?",
                Integer.class, sheetId, text.strip(), exceptId == null ? -1L : exceptId);
        if (n != null && n > 0) return true;
        Integer a = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = LOWER(?)",
                Integer.class, sheetId, text.strip());
        return a != null && a > 0;
    }

    /**
     * The other sheets of the sheet's tree, among the sheets that exist: its ancestors, then its
     * descendants (its children, their children, and so on); each once, the sheet itself never.
     */
    public List<String> treeOf(String sheetId) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (String a : net.officefloor.hq.app.setting.SettingRepository.ancestorsOf(jdbc, sheetId, Integer.MAX_VALUE)) {
            if (sheetExists(a)) out.add(a);
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheetId);
        java.util.Deque<String> queue = new java.util.ArrayDeque<>();
        queue.add(sheetId);
        while (!queue.isEmpty()) {
            String at = queue.poll();
            for (String child : jdbc.queryForList("SELECT s.sheet_id FROM sheet_setting s JOIN sheet h ON h.id = s.sheet_id"
                    + " WHERE s.setting_key = ? AND s.setting_value = ? ORDER BY s.sheet_id", String.class,
                    net.officefloor.hq.app.setting.SettingRepository.PARENT, at)) {
                if (!seen.add(child)) continue;
                out.add(child);
                queue.add(child);
            }
        }
        out.remove(sheetId);
        return new ArrayList<>(out);
    }

    /**
     * Whether the text equals, without regard to case, a name or alias on another sheet of the sheet's
     * tree, leaving out the one person excepted (on the sheet given; both may be null).
     */
    public boolean treeTaken(String sheetId, String text, String exceptSheet, Long exceptId) {
        String key = text.strip();
        long except = exceptId == null ? -1L : exceptId;
        String exSheet = exceptSheet == null ? "" : exceptSheet;
        for (String other : treeOf(sheetId)) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?)"
                    + " AND NOT (sheet_id = ? AND id = ?)", Integer.class, other, key, exSheet, except);
            if (n != null && n > 0) return true;
            Integer a = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias_key = LOWER(?)"
                    + " AND NOT (sheet_id = ? AND person_id = ?)", Integer.class, other, key, exSheet, except);
            if (a != null && a > 0) return true;
        }
        return false;
    }

    /** Whether the text is in use on the sheet (other than as the excepted person's name) or anywhere else in its tree. */
    public boolean takenInTree(String sheetId, String text, Long exceptId) {
        return nameOrAliasTaken(sheetId, text, exceptId) || treeTaken(sheetId, text, null, null);
    }

    /** The ids of the people on the sheet whose name or an alias is a name or alias on another sheet of its tree. */
    public java.util.Set<Long> clashing(String sheetId) {
        java.util.Set<Long> out = new java.util.HashSet<>();
        List<String> tree = treeOf(sheetId);
        if (tree.isEmpty()) return out;
        java.util.Set<String> used = new java.util.HashSet<>();
        for (String other : tree) {
            used.addAll(jdbc.queryForList("SELECT name_key FROM person WHERE sheet_id = ?", String.class, other));
            used.addAll(jdbc.queryForList("SELECT alias_key FROM person_alias WHERE sheet_id = ?", String.class, other));
        }
        jdbc.query("SELECT id, name_key FROM person WHERE sheet_id = ?", rs -> {
            if (used.contains(rs.getString(2))) out.add(rs.getLong(1));
        }, sheetId);
        jdbc.query("SELECT person_id, alias_key FROM person_alias WHERE sheet_id = ?", rs -> {
            if (used.contains(rs.getString(2))) out.add(rs.getLong(1));
        }, sheetId);
        return out;
    }

    /**
     * The person on the sheet with this name, or with this alias, compared without regard to case or
     * surrounding spaces.
     */
    public Optional<Person> findByName(String sheetId, String name) {
        Optional<Person> named = jdbc.query("SELECT " + COLUMNS + " FROM person WHERE sheet_id = ? AND name_key = LOWER(?)", ROW,
                sheetId, name.strip()).stream().findFirst();
        if (named.isEmpty()) {
            named = jdbc.query("SELECT " + COLUMNS.replaceAll("(^|, )", "$1p.") + " FROM person p JOIN person_alias a ON a.person_id = p.id"
                    + " WHERE a.sheet_id = ? AND a.alias_key = LOWER(?)", ROW, sheetId, name.strip()).stream().findFirst();
        }
        return named.map(this::withGrades);
    }

    /** Locks the rows of the sheet and the other sheets of its tree, in id order, so names across the tree are checked one change after the other. */
    public void lockTree(String sheetId) {
        java.util.TreeSet<String> ids = new java.util.TreeSet<>(treeOf(sheetId));
        ids.add(sheetId);
        for (String id : ids) lockSheet(id);
    }

    /** Locks the sheet's row until the transaction ends, so changes to its names and aliases are made one after the other. */
    public void lockSheet(String sheetId) {
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", rs -> {
        }, sheetId);
    }

    /** Orders as names are compared: without regard to case (then as written, so the order is stable). */
    private static final java.util.Comparator<String> AS_NAMES = java.util.Comparator
            .comparing((String s) -> s.toLowerCase(java.util.Locale.ROOT)).thenComparing(java.util.Comparator.naturalOrder());

    /** Gives the person the alias (stored without surrounding spaces), as added on the sheet's today. */
    public void addAlias(String sheetId, long personId, String alias, String by) {
        jdbc.update("INSERT INTO person_alias (sheet_id, person_id, alias, created_by, made_on)"
                + " VALUES (?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?))", sheetId, personId, alias.strip(), by, sheetId);
    }

    /** The person's aliases, sorted as names are compared. */
    public List<String> aliases(String sheetId, long personId) {
        List<String> out = new ArrayList<>(jdbc.queryForList(
                "SELECT alias FROM person_alias WHERE sheet_id = ? AND person_id = ?", String.class, sheetId, personId));
        out.sort(AS_NAMES);
        return out;
    }

    /** Every person's aliases on the sheet (those added while its today was on or before the date, when given), sorted as names are compared. */
    public List<AliasLink> aliasLinks(String sheetId, java.time.LocalDate asOf) {
        List<AliasLink> out = new ArrayList<>(asOf == null
                ? jdbc.query("SELECT person_id, alias FROM person_alias WHERE sheet_id = ?",
                        (rs, n) -> new AliasLink(rs.getLong(1), rs.getString(2)), sheetId)
                : jdbc.query("SELECT person_id, alias FROM person_alias WHERE sheet_id = ? AND made_on <= ?",
                        (rs, n) -> new AliasLink(rs.getLong(1), rs.getString(2)), sheetId, java.sql.Date.valueOf(asOf)));
        out.sort(java.util.Comparator.comparing(AliasLink::alias, AS_NAMES));
        return out;
    }

    /** Whether another person on the sheet has this contact (null: none, never taken). */
    public boolean contactTaken(String sheetId, String contact, Long exceptId) {
        if (contact == null) return false;
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND contact = ? AND id <> ?",
                Integer.class, sheetId, contact, exceptId == null ? -1L : exceptId);
        return n != null && n > 0;
    }

    public Person insert(String sheetId, String name, String grade, Integer terms, String contact, String tags, String by) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO person (sheet_id, name, grade, created_by, terms, added_on, contact, position, tags)"
                            + " VALUES (?, ?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?), ?,"
                            + " (SELECT COALESCE(MAX(position), 0) + 1 FROM person WHERE sheet_id = ?), ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setString(3, grade);
            ps.setString(4, by);
            if (terms == null) ps.setNull(5, java.sql.Types.INTEGER);
            else ps.setInt(5, terms);
            ps.setString(6, sheetId);
            ps.setString(7, contact);
            ps.setString(8, sheetId);
            ps.setString(9, tags);
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        logEdit(sheetId, id, name, terms, contact, tags);
        // the grade a person is first given applies from the beginning of time
        recordGrade(sheetId, id, grade, null, by);
        return new Person(id, sheetId, name, grade, 0L, 0, null, null, null, List.of(),
                List.of(new PersonGrade(grade, null)), terms, contact, List.of(), tags);
    }

    /** Sets the date the person is retired from. */
    public void retire(String sheetId, long id, java.time.LocalDate from) {
        jdbc.update("UPDATE person SET retired_from = ? WHERE sheet_id = ? AND id = ?",
                java.sql.Date.valueOf(from), sheetId, id);
        jdbc.update("INSERT INTO person_retire_log (sheet_id, person_id, retired_from, made_on)"
                + " SELECT ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, id, java.sql.Date.valueOf(from), sheetId);
    }

    /**
     * Unretires the person on the day: they are no longer retired, and the retirement is kept as a past
     * one from its from-date to the day.
     */
    public void unretire(String sheetId, long id, java.time.LocalDate from, java.time.LocalDate on) {
        jdbc.update("UPDATE person SET retired_from = NULL WHERE sheet_id = ? AND id = ?", sheetId, id);
        jdbc.update("INSERT INTO person_retirement (sheet_id, person_id, from_date, to_date, made_on)"
                + " SELECT ?, ?, ?, ?, today FROM sheet WHERE id = ?", sheetId, id, java.sql.Date.valueOf(from),
                java.sql.Date.valueOf(on), sheetId);
        jdbc.update("INSERT INTO person_retire_log (sheet_id, person_id, retired_from, made_on)"
                + " SELECT ?, ?, NULL, today FROM sheet WHERE id = ?", sheetId, id, sheetId);
    }

    /** The person's past retirements, oldest first. */
    public List<PersonRetirement> retirements(String sheetId, long personId) {
        return jdbc.query("SELECT from_date, to_date FROM person_retirement WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                (rs, n) -> new PersonRetirement(rs.getObject(1, java.time.LocalDate.class),
                        rs.getObject(2, java.time.LocalDate.class)), sheetId, personId);
    }

    /** Every person's past retirements on the sheet, oldest first, by person id. */
    private Map<Long, List<PersonRetirement>> retirementsBySheet(String sheetId) {
        Map<Long, List<PersonRetirement>> out = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_retirement WHERE sheet_id = ? ORDER BY id", rs -> {
            out.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new PersonRetirement(
                    rs.getObject(2, java.time.LocalDate.class), rs.getObject(3, java.time.LocalDate.class)));
        }, sheetId);
        return out;
    }

    /** Adds a hold to the person, keeping their other holds. */
    public void addHold(String sheetId, long personId, PersonHold hold, String by) {
        jdbc.update("INSERT INTO person_hold (sheet_id, person_id, from_date, to_date, created_by, made_on)"
                + " VALUES (?, ?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?))",
                sheetId, personId, java.sql.Date.valueOf(hold.from()),
                hold.to() == null ? null : java.sql.Date.valueOf(hold.to()), by, sheetId);
    }

    /** The person's holds, oldest first. */
    public List<PersonHold> holds(String sheetId, long personId) {
        return jdbc.query("SELECT from_date, to_date FROM person_hold WHERE sheet_id = ? AND person_id = ? ORDER BY id",
                (rs, n) -> new PersonHold(rs.getObject(1, java.time.LocalDate.class),
                        rs.getObject(2, java.time.LocalDate.class)), sheetId, personId);
    }

    /** Every person's holds on the sheet, oldest first, by the person's id. */
    public Map<Long, List<PersonHold>> holdsBySheet(String sheetId) {
        Map<Long, List<PersonHold>> holds = new HashMap<>();
        jdbc.query("SELECT person_id, from_date, to_date FROM person_hold WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    holds.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new PersonHold(
                            rs.getObject(2, java.time.LocalDate.class), rs.getObject(3, java.time.LocalDate.class)));
                }, sheetId);
        return holds;
    }

    /**
     * Saves the person's values and version, only when the stored person is still at the version
     * the edit was made from. Whether it was saved.
     */
    public boolean update(Person person, long fromVersion) {
        boolean saved = jdbc.update("UPDATE person SET name = ?, version = ?, terms = ?, contact = ?, tags = ? WHERE sheet_id = ? AND id = ? AND version = ?",
                person.name(), person.version(), person.terms(), person.contact(), person.tags(), person.sheetId(), person.id(), fromVersion) == 1;
        if (saved) logEdit(person.sheetId(), person.id(), person.name(), person.terms(), person.contact(), person.tags());
        return saved;
    }

    /** Every person's patrons on the sheet, in the order they were named. */
    public List<PatronLink> patrons(String sheetId) {
        return jdbc.query("SELECT person_id, patron_id FROM person_patron WHERE sheet_id = ? ORDER BY person_id, named_seq",
                (rs, n) -> new PatronLink(rs.getLong("person_id"), rs.getLong("patron_id")), sheetId);
    }

    /** The ids of the person's patrons, in the order they were named. */
    public List<Long> patronIds(String sheetId, long personId) {
        return jdbc.queryForList("SELECT patron_id FROM person_patron WHERE sheet_id = ? AND person_id = ? ORDER BY named_seq",
                Long.class, sheetId, personId);
    }

    /** Names the patron for the person. */
    public void addPatron(String sheetId, long personId, long patronId, String by) {
        jdbc.update("INSERT INTO person_patron (sheet_id, person_id, patron_id, created_by, made_on)"
                + " VALUES (?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?))", sheetId, personId, patronId, by, sheetId);
    }

    /** Starts the user watching the person; whether they were not watching before. */
    public boolean watch(String sheetId, long personId, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person_watch WHERE person_id = ? AND user_name = ?",
                Integer.class, personId, user);
        if (n != null && n > 0) return false;
        jdbc.update("INSERT INTO person_watch (sheet_id, person_id, user_name, made_on)"
                + " VALUES (?, ?, ?, (SELECT today FROM sheet WHERE id = ?))", sheetId, personId, user, sheetId);
        return true;
    }

    /** Stops the user watching the person; whether they were watching. */
    public boolean unwatch(String sheetId, long personId, String user) {
        return jdbc.update("DELETE FROM person_watch WHERE sheet_id = ? AND person_id = ? AND user_name = ?", sheetId,
                personId, user) > 0;
    }

    /** The ids of the people the user watches on the sheet. */
    public List<Long> watchedBy(String sheetId, String user) {
        return jdbc.queryForList("SELECT person_id FROM person_watch WHERE sheet_id = ? AND user_name = ? ORDER BY id",
                Long.class, sheetId, user);
    }

    /** The ids of the people the user started watching on the sheet while its today was on or before the date. */
    public List<Long> watchedByAsOf(String sheetId, String user, java.time.LocalDate date) {
        return jdbc.queryForList("SELECT person_id FROM person_watch WHERE sheet_id = ? AND user_name = ? AND made_on <= ?"
                + " ORDER BY id", Long.class, sheetId, user, java.sql.Date.valueOf(date));
    }

    /**
     * Folds the merged person into the other, then takes them off the sheet: their name and aliases
     * become the other's aliases; their patrons are added to the other's (not the other themselves, none
     * named twice); anyone naming them as patron names the other instead (not themselves, none named
     * twice); their statements, holds, watchers, grades, contact and history go with them. Their claims
     * and pool memberships must have been moved before.
     */
    public void merge(String sheetId, Person from, Person into, String by, List<Long> movedClaims) {
        long f = from.id(), t = into.id();
        List<Long> movedAliases = jdbc.queryForList("SELECT id FROM person_alias WHERE sheet_id = ? AND person_id = ?",
                Long.class, sheetId, f);
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ?", t, sheetId, f);
        jdbc.update("UPDATE plan SET person_id = ? WHERE sheet_id = ? AND person_id = ?", t, sheetId, f);
        // the merged person's patrons, kept in the order named (not the other, not one they name already)
        jdbc.update("UPDATE person_patron SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND patron_id <> ?"
                + " AND patron_id NOT IN (SELECT patron_id FROM person_patron WHERE person_id = ?)", t, sheetId, f, t, t);
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        // anyone naming the merged person names the other instead (not the other themselves, not twice)
        jdbc.update("UPDATE person_patron SET patron_id = ? WHERE sheet_id = ? AND patron_id = ? AND person_id <> ?"
                + " AND person_id NOT IN (SELECT person_id FROM person_patron WHERE patron_id = ?)", t, sheetId, f, t, t);
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND patron_id = ?", sheetId, f);
        moveCrews(f, t);
        // the merged person's shares of claims go to the other, unless the other already holds one or the claim is theirs
        jdbc.update("UPDATE claim_share s SET person_id = ? WHERE s.sheet_id = ? AND s.person_id = ?"
                + " AND NOT EXISTS (SELECT 1 FROM claim_share o WHERE o.claim_id = s.claim_id AND o.person_id = ?)"
                + " AND NOT EXISTS (SELECT 1 FROM claim c WHERE c.id = s.claim_id AND c.person_id = ?)", t, sheetId, f, t, t);
        jdbc.update("DELETE FROM claim_share WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        combineStatements(sheetId, f, sheetId, t);
        foldPeriodFigures(sheetId, f, t);
        // kept so an undone merge gives the merged person back their dated grades and terms
        jdbc.update("DELETE FROM person_merged_grade WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_merged_grade_log WHERE person_id = ?", f);
        jdbc.update("DELETE FROM person_merged_terms WHERE person_id = ?", f);
        jdbc.update("INSERT INTO person_merged_grade (sheet_id, person_id, grade, from_date, set_by, set_at)"
                + " SELECT sheet_id, person_id, grade, from_date, set_by, set_at FROM person_grade WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("INSERT INTO person_merged_grade_log (id, sheet_id, person_id, grade, from_date, made_on)"
                + " SELECT id, sheet_id, person_id, grade, from_date, made_on FROM person_grade_log WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        jdbc.update("INSERT INTO person_merged_terms (sheet_id, person_id, terms, from_date, set_by, made_on)"
                + " SELECT sheet_id, person_id, terms, from_date, set_by, made_on FROM person_terms WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        for (String table : List.of("person_watch", "person_statement", "person_statement_log", "person_hold",
                "person_grade", "person_grade_log", "person_edit_log", "person_retire_log", "person_retirement", "person_terms",
                "person_approver", "person_flag")) {
            jdbc.update("DELETE FROM " + table + " WHERE sheet_id = ? AND person_id = ?", sheetId, f);
        }
        jdbc.update("INSERT INTO person_merged (id, sheet_id, name, grade, version, statement_count, stated_total,"
                + " statement_date, retired_from, terms, contact, tags, added_on, merged_on, position, into_id, merged_by, merge_seq,"
                + " created_by, origin, transferred_on, transferred_by) SELECT id, sheet_id, name, grade,"
                + " version, statement_count, stated_total, statement_date, retired_from, terms, contact, tags, added_on,"
                + " (SELECT today FROM sheet WHERE id = ?), position, ?, ?, NEXT VALUE FOR person_merge_seq,"
                + " created_by, origin, transferred_on, transferred_by FROM person WHERE sheet_id = ? AND id = ?",
                sheetId, t, by, sheetId, f);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", sheetId, f);
        addAlias(sheetId, t, from.name(), by);
        jdbc.update("DELETE FROM person_merge_item WHERE merged_id = ?", f);
        for (Long id : movedClaims) jdbc.update("INSERT INTO person_merge_item (merged_id, kind, item_id) VALUES (?, 'CLAIM', ?)", f, id);
        for (Long id : movedAliases) jdbc.update("INSERT INTO person_merge_item (merged_id, kind, item_id) VALUES (?, 'ALIAS', ?)", f, id);
        jdbc.update("INSERT INTO person_merge_item (merged_id, kind, item_id) SELECT ?, 'NAME', id FROM person_alias"
                + " WHERE sheet_id = ? AND person_id = ? AND alias = ?", f, sheetId, t, from.name().strip());
    }

    /** The last merge into a person on a sheet: the merged person's id and name, who merged and on which sheet-today. */
    public record LastMerge(long mergedId, String name, String by, java.time.LocalDate on) {
    }

    /** The last merge into the person still to be undone (null for none). */
    public LastMerge lastMergeInto(String sheetId, long intoId) {
        return jdbc.query("SELECT id, name, merged_by, merged_on FROM person_merged WHERE sheet_id = ? AND into_id = ?"
                + " AND merge_seq IS NOT NULL ORDER BY merge_seq DESC LIMIT 1",
                (rs, n) -> new LastMerge(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getObject(4, java.time.LocalDate.class)),
                sheetId, intoId).stream().findFirst().orElse(null);
    }

    /** The claims a merge moved from the merged person that the person merged into still has, in the order they are listed. */
    public List<Long> mergedClaims(String sheetId, long mergedId, long intoId) {
        return jdbc.queryForList("SELECT c.id FROM claim c WHERE c.sheet_id = ? AND c.person_id = ? AND c.id IN"
                + " (SELECT item_id FROM person_merge_item WHERE merged_id = ? AND kind = 'CLAIM') ORDER BY c.listed, c.id",
                Long.class, sheetId, intoId, mergedId);
    }

    /**
     * Brings the merged person back onto the sheet, last in the list, as they stood when merged: the aliases
     * the merge moved to the other (that the other still has) are theirs again, and the alias their name
     * became is dropped. Their claims must be moved back separately.
     */
    public void unmerge(String sheetId, long mergedId, long intoId) {
        jdbc.update("INSERT INTO person (id, sheet_id, name, grade, created_by, version, statement_count, stated_total,"
                + " statement_date, retired_from, terms, contact, tags, added_on, position, origin, transferred_on, transferred_by)"
                + " SELECT id, sheet_id, name, grade, COALESCE(created_by, merged_by, ''), version, statement_count, stated_total,"
                + " statement_date, retired_from, terms, contact, tags, added_on,"
                + " (SELECT COALESCE(MAX(position), 0) + 1 FROM person WHERE sheet_id = ?), origin, transferred_on, transferred_by"
                + " FROM person_merged WHERE sheet_id = ? AND id = ?", sheetId, sheetId, mergedId);
        jdbc.update("INSERT INTO person_grade (sheet_id, person_id, grade, from_date, set_by, set_at)"
                + " SELECT sheet_id, person_id, grade, from_date, set_by, set_at FROM person_merged_grade WHERE sheet_id = ? AND person_id = ?",
                sheetId, mergedId);
        jdbc.update("INSERT INTO person_grade_log (id, sheet_id, person_id, grade, from_date, made_on)"
                + " SELECT id, sheet_id, person_id, grade, from_date, made_on FROM person_merged_grade_log WHERE sheet_id = ? AND person_id = ?",
                sheetId, mergedId);
        jdbc.update("INSERT INTO person_terms (sheet_id, person_id, terms, from_date, set_by, made_on)"
                + " SELECT sheet_id, person_id, terms, from_date, set_by, made_on FROM person_merged_terms WHERE sheet_id = ? AND person_id = ?",
                sheetId, mergedId);
        for (String table : List.of("person_merged_grade", "person_merged_grade_log", "person_merged_terms")) {
            jdbc.update("DELETE FROM " + table + " WHERE person_id = ?", mergedId);
        }
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ? AND id IN"
                + " (SELECT item_id FROM person_merge_item WHERE merged_id = ? AND kind = 'NAME')", sheetId, intoId, mergedId);
        jdbc.update("UPDATE person_alias SET person_id = ? WHERE sheet_id = ? AND person_id = ? AND id IN"
                + " (SELECT item_id FROM person_merge_item WHERE merged_id = ? AND kind = 'ALIAS')", mergedId, sheetId, intoId, mergedId);
        jdbc.update("DELETE FROM person_merge_item WHERE merged_id = ?", mergedId);
        jdbc.update("DELETE FROM person_merged WHERE sheet_id = ? AND id = ?", sheetId, mergedId);
    }

    /**
     * Adds the merged person's figures fixed for the sheet's periods (due-totals and carried figures fixed
     * when a period closed or soft-closed, and opening balances) to the other's, so the periods' totals keep
     * them; the merged person's own rows are dropped.
     */
    private void foldPeriodFigures(String sheetId, long f, long t) {
        String[][] tables = { { "period_person_total", "total" }, { "period_person_carried", "carried" },
                { "period_person_opening", "amount" } };
        String ofSheet = " AND period_id IN (SELECT id FROM period WHERE sheet_id = ?)";
        for (String[] tc : tables) {
            String table = tc[0], col = tc[1];
            // add to the other's row where they have one for the period
            jdbc.update("UPDATE " + table + " o SET " + col + " = " + col + " + (SELECT m." + col + " FROM " + table
                    + " m WHERE m.period_id = o.period_id AND m.person_id = ?) WHERE o.person_id = ?"
                    + " AND o.period_id IN (SELECT id FROM period WHERE sheet_id = ?)"
                    + " AND EXISTS (SELECT 1 FROM " + table + " m WHERE m.period_id = o.period_id AND m.person_id = ?)",
                    f, t, sheetId, f);
            jdbc.update("DELETE FROM " + table + " m WHERE m.person_id = ?" + ofSheet
                    + " AND EXISTS (SELECT 1 FROM " + table + " o WHERE o.period_id = m.period_id AND o.person_id = ?)",
                    f, sheetId, t);
            // otherwise the merged person's row becomes the other's
            jdbc.update("UPDATE " + table + " SET person_id = ? WHERE person_id = ?" + ofSheet, t, f, sheetId);
        }
    }

    /**
     * Hands the merged person's crews to the other: crews they lead are led by the other (who then stops
     * being a plain member there), and their memberships become the other's (dropped where the other leads
     * that crew or is in it already).
     */
    private void moveCrews(long f, long t) {
        jdbc.update("DELETE FROM crew_member WHERE person_id = ? AND crew_id IN (SELECT id FROM crew WHERE lead_id = ?)", t, f);
        jdbc.update("UPDATE crew SET lead_id = ? WHERE lead_id = ?", t, f);
        jdbc.update("DELETE FROM crew_member WHERE person_id = ? AND (crew_id IN (SELECT id FROM crew WHERE lead_id = ?)"
                + " OR crew_id IN (SELECT crew_id FROM crew_member WHERE person_id = ?))", f, t, t);
        jdbc.update("UPDATE crew_member SET person_id = ? WHERE person_id = ?", t, f);
    }

    /**
     * Takes a person leaving the sheet out of its crews: their memberships go, and the crews they lead stay
     * (with their members) without a lead.
     */
    private void dropCrews(long id) {
        jdbc.update("DELETE FROM crew_member WHERE person_id = ?", id);
        jdbc.update("UPDATE crew SET lead_id = NULL WHERE lead_id = ?", id);
    }

    /**
     * Moves the person to the other sheet, then takes them off this one: their dated grades, terms,
     * contact, aliases and statements go with them; their holds, retirement,
     * watchers, patron links both ways and pool memberships are dropped. They count as added on the other
     * sheet's today. Their claims must have been moved before.
     */
    public void transfer(String sheetId, Person person, String toSheetId, String by) {
        long id = person.id();
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", sheetId, id, id);
        jdbc.update("DELETE FROM pool_member WHERE person_id = ?", id);
        dropCrews(id);
        for (String table : List.of("person_watch", "person_statement_log", "person_hold",
                "person_grade_log", "person_edit_log", "person_retire_log", "person_retirement")) {
            jdbc.update("DELETE FROM " + table + " WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        }
        // their statements go with them, as do the figures those statements bound their claims to
        jdbc.update("UPDATE person_statement SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheetId, sheetId, id);
        jdbc.update("UPDATE person_grade SET sheet_id = ? WHERE sheet_id = ? AND person_id = ?", toSheetId, sheetId, id);
        jdbc.update("UPDATE person_terms SET sheet_id = ?, made_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE sheet_id = ? AND person_id = ?", toSheetId, toSheetId, sheetId, id);
        jdbc.update("INSERT INTO person_grade_log (sheet_id, person_id, grade, from_date, made_on)"
                + " SELECT g.sheet_id, g.person_id, g.grade, g.from_date, s.today FROM person_grade g JOIN sheet s ON s.id = g.sheet_id"
                + " WHERE g.sheet_id = ? AND g.person_id = ? ORDER BY g.from_date NULLS FIRST", toSheetId, id);
        jdbc.update("UPDATE person_alias SET sheet_id = ?, made_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE sheet_id = ? AND person_id = ?", toSheetId, toSheetId, sheetId, id);
        jdbc.update("UPDATE person SET sheet_id = ?, origin = ?,"
                + " version = version + 1, added_on = (SELECT today FROM sheet WHERE id = ?),"
                + " position = (SELECT COALESCE(MAX(p.position), 0) + 1 FROM person p WHERE p.sheet_id = ?)"
                + " WHERE sheet_id = ? AND id = ?",
                toSheetId, sheetId, toSheetId, toSheetId, sheetId, id);
        jdbc.update("UPDATE person SET transferred_on = (SELECT today FROM sheet WHERE id = ?), transferred_by = ?"
                + " WHERE sheet_id = ? AND id = ?", toSheetId, by, toSheetId, id);
        logEdit(toSheetId, id, person.name(), person.terms(), person.contact(), person.tags());
        jdbc.update("INSERT INTO person_statement_log (sheet_id, person_id, seq, due_total, stated_on, made_on)"
                + " SELECT p.sheet_id, p.id, p.statement_count, p.stated_total, p.statement_date, s.today FROM person p"
                + " JOIN sheet s ON s.id = p.sheet_id WHERE p.sheet_id = ? AND p.id = ? AND p.statement_count > 0", toSheetId, id);
    }

    /**
     * Moves the person to the other sheet by merging them into a person already there, then takes them off
     * this sheet: their name and aliases become the other's aliases (a text the other sheet already holds
     * as written is not added twice); their statements are combined with the other's (see
     * combineStatements); their holds, retirement, watchers, patron links both ways, pool memberships, grades, terms, contact and history are dropped. Their claims must have been
     * moved to the other person before.
     */
    public void transferInto(String sheetId, Person person, String toSheetId, Person into, String by) {
        long id = person.id();
        jdbc.update("DELETE FROM person_patron WHERE sheet_id = ? AND (person_id = ? OR patron_id = ?)", sheetId, id, id);
        jdbc.update("DELETE FROM pool_member WHERE person_id = ?", id);
        dropCrews(id);
        combineStatements(sheetId, id, toSheetId, into.id());
        for (String table : List.of("person_watch", "person_statement", "person_statement_log", "person_hold",
                "person_grade", "person_grade_log", "person_edit_log", "person_retire_log", "person_retirement", "person_terms",
                "person_approver", "person_flag")) {
            jdbc.update("DELETE FROM " + table + " WHERE sheet_id = ? AND person_id = ?", sheetId, id);
        }
        jdbc.update("DELETE FROM person_alias WHERE sheet_id = ? AND person_id = ? AND (alias = ?"
                + " OR alias IN (SELECT o.alias FROM person_alias o WHERE o.sheet_id = ?))", sheetId, id, into.name(), toSheetId);
        jdbc.update("UPDATE person_alias SET sheet_id = ?, person_id = ?, made_on = (SELECT today FROM sheet WHERE id = ?)"
                + " WHERE sheet_id = ? AND person_id = ?", toSheetId, into.id(), toSheetId, sheetId, id);
        jdbc.update("DELETE FROM person WHERE sheet_id = ? AND id = ?", sheetId, id);
        Integer held = jdbc.queryForObject("SELECT COUNT(*) FROM person_alias WHERE sheet_id = ? AND alias = ?",
                Integer.class, toSheetId, person.name().strip());
        if (!person.name().strip().equals(into.name()) && (held == null || held == 0)) {
            addAlias(toSheetId, into.id(), person.name(), by);
        }
    }

    /**
     * Gives the person merged in (on the first sheet) to the person they are merged into (on the second):
     * the receiving person's statement count becomes their own plus the other's, the other's statements
     * come first in the receiving person's history, and the receiving person's last statement stays
     * theirs (or, having none, becomes the other's).
     */
    private void combineStatements(String fromSheetId, long fromId, String intoSheetId, long intoId) {
        Map<String, Object> from = jdbc.queryForMap("SELECT statement_count, stated_total, statement_date FROM person"
                + " WHERE sheet_id = ? AND id = ?", fromSheetId, fromId);
        Map<String, Object> into = jdbc.queryForMap("SELECT statement_count, stated_total, statement_date FROM person"
                + " WHERE sheet_id = ? AND id = ?", intoSheetId, intoId);
        int m = ((Number) from.get("STATEMENT_COUNT")).intValue();
        int n = ((Number) into.get("STATEMENT_COUNT")).intValue();
        if (m <= 0) return;
        // the receiving person's own statements are numbered after the other's
        jdbc.update("UPDATE person_statement SET seq = -(seq + ?) WHERE sheet_id = ? AND person_id = ?", m, intoSheetId, intoId);
        jdbc.update("UPDATE person_statement SET seq = -seq WHERE sheet_id = ? AND person_id = ? AND seq < 0", intoSheetId, intoId);
        jdbc.update("UPDATE person_statement SET sheet_id = ?, person_id = ? WHERE sheet_id = ? AND person_id = ?",
                intoSheetId, intoId, fromSheetId, fromId);
        Map<String, Object> last = n > 0 ? into : from;
        int count = n + m;
        jdbc.update("UPDATE person SET statement_count = ?, stated_total = ?, statement_date = ? WHERE sheet_id = ? AND id = ?",
                count, last.get("STATED_TOTAL"), last.get("STATEMENT_DATE"), intoSheetId, intoId);
        // the as-of view sees the combined count and last statement from the second sheet's today on
        jdbc.update("INSERT INTO person_statement_log (sheet_id, person_id, seq, due_total, stated_on, made_on)"
                + " SELECT ?, ?, ?, ?, ?, today FROM sheet WHERE id = ?",
                intoSheetId, intoId, count, last.get("STATED_TOTAL"), last.get("STATEMENT_DATE"), intoSheetId);
    }

    /** Each person's place in the sheet's list, counting from 0, by their id. */
    public Map<Long, Integer> listOrder(String sheetId) {
        Map<Long, Integer> order = new HashMap<>();
        for (Long id : jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? ORDER BY position, id", Long.class, sheetId)) {
            order.put(id, order.size());
        }
        return order;
    }

    /**
     * Swaps the person with the one above (up) or below (down) them in the list; returns their new place
     * counting from 1, or -1 when there is no one there to swap with.
     */
    public int move(String sheetId, long id, boolean up) {
        lockSheet(sheetId);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, position FROM person WHERE sheet_id = ? ORDER BY position, id", sheetId);
        int at = -1;
        for (int i = 0; i < rows.size(); i++) {
            if (((Number) rows.get(i).get("ID")).longValue() == id) at = i;
        }
        int to = up ? at - 1 : at + 1;
        if (at < 0 || to < 0 || to >= rows.size()) return -1;
        // renumber so that every position is distinct, then swap the two
        for (int i = 0; i < rows.size(); i++) {
            int place = i == at ? to : i == to ? at : i;
            jdbc.update("UPDATE person SET position = ? WHERE sheet_id = ? AND id = ?", place + 1L, sheetId,
                    ((Number) rows.get(i).get("ID")).longValue());
        }
        return to + 1;
    }

    /**
     * How the person on the sheet arrived by transfer: the sheet they came from, the sheet's today they
     * arrived on and who transferred them; null when they did not arrive by transfer.
     */
    public Arrival arrival(String sheetId, long id) {
        List<Arrival> found = jdbc.query("SELECT origin, transferred_on, transferred_by FROM person"
                + " WHERE sheet_id = ? AND id = ? AND origin IS NOT NULL AND transferred_on IS NOT NULL",
                (rs, n) -> new Arrival(rs.getString(1), rs.getDate(2).toLocalDate(), rs.getString(3)), sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** A transferred person's arrival: the sheet they came from, the day they arrived on and by whom. */
    public record Arrival(String origin, java.time.LocalDate on, String by) {
    }

    /** The sheet each transferred person on the sheet came from, by their id (no entry for anyone else). */
    public Map<Long, String> origins(String sheetId) {
        Map<Long, String> out = new HashMap<>();
        jdbc.query("SELECT id, origin FROM person WHERE sheet_id = ? AND origin IS NOT NULL",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> { out.put(rs.getLong(1), rs.getString(2)); }, sheetId);
        return out;
    }

    /** The sheet the person on the sheet with this name (case and surrounding spaces ignored) came from; null for none. */
    public String originOf(String sheetId, String name) {
        List<String> found = jdbc.queryForList("SELECT origin FROM person WHERE sheet_id = ? AND LOWER(TRIM(name)) = ?"
                + " AND origin IS NOT NULL", String.class, sheetId, name.strip().toLowerCase(java.util.Locale.ROOT));
        return found.isEmpty() ? null : found.get(0);
    }
}
