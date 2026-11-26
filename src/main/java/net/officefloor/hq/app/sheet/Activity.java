package net.officefloor.hq.app.sheet;

import java.util.List;

/** The activity of a sheet: one line {@code <user> <EVENT> <count>} per user and event of its audit lines, sorted by
 *  user then event. */
public record Activity(List<String> lines) {
}
