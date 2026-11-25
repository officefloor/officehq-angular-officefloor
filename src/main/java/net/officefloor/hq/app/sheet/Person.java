package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A person kept on a sheet, as sent to the screen. {@code grade} is A, B or C; {@code claimed} is the
 * sum of their claims' amounts with two decimals; {@code claims} are listed newest first.
 */
public record Person(long id, String name, String grade, String claimed, List<Claim> claims) {
}
