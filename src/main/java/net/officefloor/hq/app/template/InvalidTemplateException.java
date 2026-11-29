package net.officefloor.hq.app.template;

/** A claim template, its sheet or the signed-in user are missing or not allowed. */
public class InvalidTemplateException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidTemplateException(String message) {
        super(message);
    }
}
