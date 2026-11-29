package net.officefloor.hq.app.person;

/**
 * A transfer that went through: the person's name, the figures last reported for them on the sheet they
 * left, and the name of the person on the other sheet they were merged into (null when they arrived as
 * themselves).
 */
public record Transferred(String name, net.officefloor.hq.app.Rollup.Figures departed, String into) {
}
