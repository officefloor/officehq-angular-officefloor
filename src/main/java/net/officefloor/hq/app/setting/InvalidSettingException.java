package net.officefloor.hq.app.setting;

/** A role or setting is missing or not allowed. */
public class InvalidSettingException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidSettingException(String message) {
        super(message);
    }
}
