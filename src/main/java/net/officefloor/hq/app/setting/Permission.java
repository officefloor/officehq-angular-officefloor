package net.officefloor.hq.app.setting;

/** An entry of the permission matrix once read and checked: the action and its roles, comma separated ("": the standing rule). */
public record Permission(String action, String roles) {
}
