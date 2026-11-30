package net.officefloor.hq.app.settings;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the delegations of the steward role on each sheet. */
@Repository
public class DelegationRepository {

    private final JdbcTemplate jdbc;

    public DelegationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Record a delegation of the steward role. */
    public void add(String sheetId, String user, String by, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO sheet_delegation (sheet_id, user_name, delegated_by, from_date, to_date) "
                + "VALUES (?, ?, ?, ?, ?)", sheetId, user, by, Date.valueOf(from), Date.valueOf(to));
    }

    /** The delegations made on the sheet, in the order they were made. */
    public List<DelegationResponse> all(String sheetId) {
        return jdbc.query("SELECT user_name, delegated_by, from_date, to_date FROM sheet_delegation "
                + "WHERE sheet_id = ? ORDER BY id",
                (rs, n) -> new DelegationResponse(rs.getString("user_name"), rs.getString("delegated_by"),
                        rs.getDate("from_date").toLocalDate().toString(),
                        rs.getDate("to_date").toLocalDate().toString()),
                sheetId);
    }

    /**
     * The steward who delegated the steward role to the user for a range holding the sheet's today
     * (the latest such delegation); empty when the user is not acting as a steward by delegation.
     */
    public Optional<String> delegatorOf(String sheetId, String user) {
        if (sheetId == null || user == null) {
            return Optional.empty();
        }
        List<String> found = jdbc.queryForList("SELECT d.delegated_by FROM sheet_delegation d "
                + "JOIN sheet s ON s.id = d.sheet_id WHERE d.sheet_id = ? AND d.user_name = ? "
                + "AND s.today BETWEEN d.from_date AND d.to_date ORDER BY d.id DESC",
                String.class, sheetId.trim(), user.trim());
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }
}
