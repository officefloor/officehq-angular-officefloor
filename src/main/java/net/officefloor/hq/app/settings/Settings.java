package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's settings as the screen shows them: the clerk limit (two decimals; null when there is
 *  no limit), the roles set for user names (a name not listed is a clerk), and the floor (two
 *  decimals): the least a claim's live due can be, and the terms in days: a claim's due-by is its
 *  date plus the terms. */
public record Settings(String clerkLimit, List<Role> roles, String floor, int terms) {
}
