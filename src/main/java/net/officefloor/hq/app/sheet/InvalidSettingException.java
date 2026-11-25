package net.officefloor.hq.app.sheet;

/** The setting is unknown or its value is not valid for it. */
public class InvalidSettingException extends Exception {
    public InvalidSettingException(String message) {
        super(message);
    }
}
