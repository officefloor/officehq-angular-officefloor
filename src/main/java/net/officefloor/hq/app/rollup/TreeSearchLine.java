package net.officefloor.hq.app.rollup;

/** One person found by a tree search: their sheet, their name and their due-total as that sheet shows it ("n/a" when none). */
public record TreeSearchLine(String sheet, String name, String dueTotal) {
}
