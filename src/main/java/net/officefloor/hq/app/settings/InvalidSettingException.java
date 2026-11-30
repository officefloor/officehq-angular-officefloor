package net.officefloor.hq.app.settings;

/** A role or setting that is not acceptable. */
public class InvalidSettingException extends Exception {
    public InvalidSettingException(String message) {
        super(message);
    }
}
