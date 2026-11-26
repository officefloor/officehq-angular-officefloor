package net.officefloor.hq.app.sheet;

/** The claim template given has a blank or too long name, or an amount or note the claim form would refuse. */
public class InvalidTemplateException extends Exception {
    public InvalidTemplateException(String message) {
        super(message);
    }
}
