package net.officefloor.hq.app.rollup;

/** One person of a sheet's tree: its sheet id, name, grade in force on its sheet's today, and due-total ("n/a" for none). */
public record TreePersonLine(String sheet, String name, String grade, String dueTotal) {
}
