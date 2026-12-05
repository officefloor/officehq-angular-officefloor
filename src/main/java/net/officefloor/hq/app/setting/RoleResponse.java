package net.officefloor.hq.app.setting;

/** A role a sheet assigns to a user name: clerk, steward or viewer. */
public record RoleResponse(String user, String role) implements java.io.Serializable {
}
