package net.officefloor.hq.app.setting;

/** A sheet setting or role is not acceptable. */
public class InvalidSettingException extends Exception {

    public InvalidSettingException(String message) {
        super(message);
    }
}
