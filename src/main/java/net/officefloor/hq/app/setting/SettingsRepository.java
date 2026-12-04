package net.officefloor.hq.app.setting;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's settings: the role assigned to each user name and the clerk limit. */
@Repository
public class SettingsRepository {

    /** The role of any name the sheet assigns none to. */
    public static final String DEFAULT_ROLE = "clerk";

    private final JdbcTemplate jdbc;

    public SettingsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The roles the sheet assigns, by user name. */
    public List<RoleResponse> roles(String sheetId) {
        return jdbc.query("SELECT user_name, role FROM sheet_role WHERE sheet_id = ? ORDER BY user_name",
                (rs, i) -> new RoleResponse(rs.getString("user_name"), rs.getString("role")), sheetId);
    }

    /** The user's role on the sheet: clerk unless assigned otherwise. */
    public String role(String sheetId, String user) {
        List<String> found = jdbc.queryForList(
                "SELECT role FROM sheet_role WHERE sheet_id = ? AND user_name = ?", String.class, sheetId, user);
        return found.isEmpty() ? DEFAULT_ROLE : found.get(0);
    }

    /** Assigns a role to a user name on the sheet, replacing the one it had. */
    public void setRole(String sheetId, String user, String role) {
        jdbc.update("MERGE INTO sheet_role (sheet_id, user_name, role) KEY (sheet_id, user_name) VALUES (?, ?, ?)",
                sheetId, user, role);
    }

    /** The sheet's clerk limit in cents; null when there is none. */
    public Long clerkLimit(String sheetId) {
        List<Long> found = jdbc.query("SELECT clerk_limit_cents FROM sheet WHERE id = ?",
                (rs, i) -> {
                    long v = rs.getLong(1);
                    return rs.wasNull() ? null : v;
                }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Sets the sheet's clerk limit in cents (null: no limit). */
    public void setClerkLimit(String sheetId, Long cents) {
        jdbc.update("UPDATE sheet SET clerk_limit_cents = ? WHERE id = ?", cents, sheetId);
    }

    /** Cents as money with two decimals ("" for none). */
    public static String money(Long cents) {
        if (cents == null) return "";
        return (cents / 100) + "." + String.format("%02d", cents % 100);
    }
}
