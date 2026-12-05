package net.officefloor.hq.app.setting;

/** A role a sheet assigns to a user name: clerk, steward, viewer or restricted. */
public record RoleResponse(String user, String role) implements java.io.Serializable {
}
