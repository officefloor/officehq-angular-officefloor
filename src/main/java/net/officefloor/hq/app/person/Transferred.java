package net.officefloor.hq.app.person;

/** A transfer that went through: the person's name, and the figures last reported for them on the sheet they left. */
public record Transferred(String name, net.officefloor.hq.app.Rollup.Figures departed) {
}
