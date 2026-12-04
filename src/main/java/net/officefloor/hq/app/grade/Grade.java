package net.officefloor.hq.app.grade;

/** A grade of a sheet and whether it is retired (it can no longer be chosen for a person). */
public record Grade(String grade, boolean retired) {
}
