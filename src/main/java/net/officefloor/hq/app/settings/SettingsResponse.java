package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's settings: the roles assigned, by user name, and the clerk limit (two decimals; null: no limit). */
public record SettingsResponse(List<RoleResponse> roles, String clerkLimit) {
}
