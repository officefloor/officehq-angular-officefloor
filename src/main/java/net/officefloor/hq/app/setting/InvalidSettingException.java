package net.officefloor.hq.app.setting;

/** A setting or role change that is refused (no sheet, nobody signed in, a value not allowed). */
public class InvalidSettingException extends Exception {
    public InvalidSettingException(String message) {
        super(message);
    }
}
