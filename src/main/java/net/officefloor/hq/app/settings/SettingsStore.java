package net.officefloor.hq.app.settings;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored roles and settings, kept per sheet. */
@Service
public class SettingsStore {

    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    /** The floor a sheet starts with. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");

    private final JdbcTemplate jdbc;

    public SettingsStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Settings load(String sheetId) {
        List<Role> roles = jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new Role(rs.getString(1), rs.getString(2)), sheetId);
        BigDecimal limit = clerkLimit(sheetId);
        return new Settings(roles, limit == null ? null : limit.toPlainString(), floor(sheetId).toPlainString());
    }

    /** The user's role on the sheet: clerk unless assigned otherwise. */
    public String role(String sheetId, String user) {
        List<String> found = jdbc.query("SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?",
                (rs, i) -> rs.getString(1), sheetId, user);
        return found.isEmpty() ? CLERK : found.get(0);
    }

    public void setRole(String sheetId, String user, String role) {
        jdbc.update("MERGE INTO sheet_role (sheet_id, user_name, role) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, role);
    }

    /** The clerk limit (two decimals); null when there is no limit. */
    public BigDecimal clerkLimit(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, CLERK_LIMIT);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? null : new BigDecimal(v).setScale(2);
    }

    public void setClerkLimit(String sheetId, BigDecimal limit) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, CLERK_LIMIT, limit == null ? null : limit.toPlainString());
    }

    /** The floor (two decimals): the least a claim's live due can be; 1.00 until it is set. */
    public BigDecimal floor(String sheetId) {
        List<String> found = jdbc.query(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = ?",
                (rs, i) -> rs.getString(1), sheetId, FLOOR);
        String v = found.isEmpty() ? null : found.get(0);
        return v == null || v.isEmpty() ? DEFAULT_FLOOR : new BigDecimal(v).setScale(2);
    }

    public void setFloor(String sheetId, BigDecimal floor) {
        jdbc.update("MERGE INTO sheet_setting (sheet_id, setting_key, setting_value) KEY (sheet_id, setting_key) "
                + "VALUES (?, ?, ?)", sheetId, FLOOR, floor.setScale(2).toPlainString());
    }

    /** A live due raised to the floor; null (no rate) stays null. */
    public static BigDecimal floored(BigDecimal due, BigDecimal floor) {
        return due == null || due.compareTo(floor) >= 0 ? due : floor.setScale(2);
    }

    /** Remove every role and setting (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM sheet_role");
        jdbc.update("DELETE FROM sheet_setting");
    }
}
