package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A person kept on a sheet, as sent to the screen. {@code grade} is A, B or C; {@code claimed} is the
 * sum of their OPEN and SETTLED claims' amounts with two decimals; {@code dueTotal} is claimed times their grade's
 * rate in force on the sheet's today divided by 100, rounded half up to two decimals, or "n/a" when the grade has no rate (a settled
 * claim's fixed due does not change it); {@code claims}
 * are listed newest first.
 */
public record Person(long id, String name, String grade, String claimed, String dueTotal, List<Claim> claims) {
}
