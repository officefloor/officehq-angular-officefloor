package net.officefloor.hq.app.setting;

/** Request body to assign a role: who is acting, the user name it is for and the role (clerk or steward). */
public record RoleRequest(String user, String name, String role) {
}
