package net.officefloor.hq.app.person;

/** A merge that went through: the merged person's name and the name of the person merged into, and the figures last reported for the merged person. */
public record Merged(String from, String into, net.officefloor.hq.app.Rollup.Figures departed) {
}
