package net.officefloor.hq.app.setting;

/** A role or setting that is not valid. */
public class InvalidSettingException extends Exception {
    public InvalidSettingException(String message) {
        super(message);
    }
}
