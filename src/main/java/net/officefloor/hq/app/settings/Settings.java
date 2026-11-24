package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's settings as the screen shows them: the clerk limit (two decimals; null when there is
 *  no limit) and the roles set for user names (a name not listed is a clerk). */
public record Settings(String clerkLimit, List<Role> roles) {
}
