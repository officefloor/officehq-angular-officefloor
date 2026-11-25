package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets that have been loaded. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Ensure the sheet exists, creating it empty (today = the real date) when never loaded before. */
    public void ensure(String id) {
        jdbc.update("INSERT INTO sheet (id, today) SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM sheet WHERE id = ?)",
                id, Date.valueOf(LocalDate.now()), id);
    }

    /** The sheet's today, or null when the sheet does not exist. */
    public LocalDate today(String id) {
        List<Date> dates = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, id);
        return dates.isEmpty() ? null : dates.get(0).toLocalDate();
    }

    /** Load the sheet as stored, or null when it does not exist. */
    public Sheet find(String id) {
        LocalDate today = today(id);
        if (today == null) {
            return null;
        }
        Map<String, BigDecimal> rates = rates(id);
        List<Person> people = people(id, rates);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        BigDecimal dueTotal = BigDecimal.ZERO.setScale(2);
        for (Person p : people) {
            total = total.add(new BigDecimal(p.claimed()));
            if (!NA.equals(p.dueTotal())) {
                dueTotal = dueTotal.add(new BigDecimal(p.dueTotal()));
            }
        }
        List<Rate> rateList = new ArrayList<>();
        rates.forEach((grade, rate) -> rateList.add(new Rate(grade, rate.toPlainString())));
        return new Sheet(id, today.toString(), people, total.toPlainString(), rateList, dueTotal.toPlainString());
    }

    public void setToday(String id, LocalDate today) {
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id);
    }

    /** Shown for a due when the grade has no rate. */
    public static final String NA = "n/a";

    /** The rates set on the sheet, by grade in grade order, each a percent with two decimals. */
    public Map<String, BigDecimal> rates(String sheetId) {
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        jdbc.query("SELECT grade, rate FROM rate WHERE sheet_id = ? ORDER BY grade",
                rs -> {
                    rates.put(rs.getString("grade"), rs.getBigDecimal("rate").setScale(2));
                }, sheetId);
        return rates;
    }

    /** Set (or replace) the rate of a grade on the sheet. */
    public void setRate(String sheetId, String grade, BigDecimal rate) {
        jdbc.update("MERGE INTO rate (sheet_id, grade, rate) KEY (sheet_id, grade) VALUES (?, ?, ?)",
                sheetId, grade, rate);
    }

    /** An amount times a percent rate divided by 100, rounded half up (away from zero) to two decimals; n/a without a rate. */
    static String due(BigDecimal amount, BigDecimal rate) {
        if (rate == null) {
            return NA;
        }
        return amount.multiply(rate).divide(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** The people of the sheet in the order they were added, each with their claims (newest first), claimed and dues. */
    public List<Person> people(String sheetId, Map<String, BigDecimal> rates) {
        Map<Long, String> grades = new LinkedHashMap<>();
        jdbc.query("SELECT id, grade FROM person WHERE sheet_id = ?",
                rs -> {
                    grades.put(rs.getLong("id"), rs.getString("grade"));
                }, sheetId);
        Map<Long, List<Claim>> claims = new LinkedHashMap<>();
        Map<Long, BigDecimal> claimed = new LinkedHashMap<>();
        jdbc.query("SELECT id, person_id, amount, claim_date, note FROM claim WHERE sheet_id = ? ORDER BY id DESC",
                rs -> {
                    long pid = rs.getLong("person_id");
                    BigDecimal amount = rs.getBigDecimal("amount").setScale(2);
                    BigDecimal rate = rates.get(grades.get(pid));
                    claims.computeIfAbsent(pid, k -> new ArrayList<>()).add(new Claim(rs.getLong("id"),
                            amount.toPlainString(), rs.getDate("claim_date").toLocalDate().toString(),
                            rs.getString("note"), due(amount, rate)));
                    claimed.merge(pid, amount, BigDecimal::add);
                }, sheetId);
        return jdbc.query("SELECT id, name, grade FROM person WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> {
                    long pid = rs.getLong("id");
                    String grade = rs.getString("grade");
                    BigDecimal sum = claimed.getOrDefault(pid, BigDecimal.ZERO.setScale(2));
                    return new Person(pid, rs.getString("name"), grade, sum.toPlainString(),
                            due(sum, rates.get(grade)),
                            List.copyOf(claims.getOrDefault(pid, List.of())));
                }, sheetId);
    }

    public boolean personExists(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, personId, sheetId);
        return n != null && n > 0;
    }

    /** The name of a person of the sheet. */
    public String personName(String sheetId, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE id = ? AND sheet_id = ?", String.class,
                personId, sheetId);
    }

    /** The name of the person a claim of the sheet belongs to. */
    public String claimPersonName(String sheetId, long claimId) {
        return jdbc.queryForObject(
                "SELECT p.name FROM claim c JOIN person p ON p.id = c.person_id WHERE c.id = ? AND c.sheet_id = ?",
                String.class, claimId, sheetId);
    }

    public void addClaim(String sheetId, long personId, BigDecimal amount, LocalDate date, String note) {
        jdbc.update("INSERT INTO claim (sheet_id, person_id, amount, claim_date, note) VALUES (?, ?, ?, ?, ?)",
                sheetId, personId, amount, Date.valueOf(date), note);
    }

    /** Change a claim of the sheet; false when the sheet has no such claim. */
    public boolean updateClaim(String sheetId, long claimId, BigDecimal amount, LocalDate date, String note) {
        return jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ? WHERE id = ? AND sheet_id = ?",
                amount, Date.valueOf(date), note, claimId, sheetId) == 1;
    }

    /** Whether another person of the sheet (not {@code exceptId}) already has this name, ignoring case. */
    public boolean nameInUse(String sheetId, String name, Long exceptId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM person WHERE sheet_id = ? AND name_key = LOWER(?) AND (? IS NULL OR id <> ?)",
                Integer.class, sheetId, name, exceptId, exceptId);
        return n != null && n > 0;
    }

    public void addPerson(String sheetId, String name, String grade) {
        jdbc.update("INSERT INTO person (sheet_id, name, grade) VALUES (?, ?, ?)", sheetId, name, grade);
    }

    /** Change a person of the sheet; false when the sheet has no such person. */
    public boolean updatePerson(String sheetId, long personId, String name, String grade) {
        return jdbc.update("UPDATE person SET name = ?, grade = ? WHERE id = ? AND sheet_id = ?",
                name, grade, personId, sheetId) == 1;
    }
}
