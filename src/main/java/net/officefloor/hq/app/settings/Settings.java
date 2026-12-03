package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's settings as the screen sees them: each user's role, and the clerk limit (two decimals; null: no limit) and the floor (two decimals). */
public record Settings(List<Role> roles, String clerkLimit, String floor) {
}
