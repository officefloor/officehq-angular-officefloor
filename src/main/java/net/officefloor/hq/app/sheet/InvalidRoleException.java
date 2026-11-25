package net.officefloor.hq.app.sheet;

/** The role assignment has no user name or a role other than clerk, steward or viewer. */
public class InvalidRoleException extends Exception {
    public InvalidRoleException(String message) {
        super(message);
    }
}
