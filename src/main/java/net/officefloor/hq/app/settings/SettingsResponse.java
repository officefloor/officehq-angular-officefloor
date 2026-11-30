package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's settings: the roles assigned, by user name, the clerk limit (two decimals; null: no limit) and the floor (two decimals). */
public record SettingsResponse(List<RoleResponse> roles, String clerkLimit, String floor) {
}
