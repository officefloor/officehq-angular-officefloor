package net.officefloor.hq.app.settings;

/** A settings or role change that is refused; nothing is written. */
public class InvalidSettingException extends Exception {
    public InvalidSettingException(String message) {
        super(message);
    }
}
