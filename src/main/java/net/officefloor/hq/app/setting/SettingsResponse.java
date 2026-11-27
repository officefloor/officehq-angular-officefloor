package net.officefloor.hq.app.setting;

import java.util.List;

/** The sheet's assigned roles and its clerk limit (two decimals; null: no limit). */
public record SettingsResponse(List<RoleResponse> roles, String clerkLimit) {
}
