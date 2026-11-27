package net.officefloor.hq.app.setting;

import java.util.List;

/**
 * The sheet's assigned roles, its clerk limit (two decimals; null: no limit) and its floor (two
 * decimals): a claim's live due is at least the floor; and its terms in days (a claim's due-by is its
 * date plus these).
 */
public record SettingsResponse(List<RoleResponse> roles, String clerkLimit, String floor, int terms) {
}
