package net.officefloor.hq.app.sheet;

import net.officefloor.web.HttpHeaderParameter;

/** Refuses any change sent from a screen showing the sheet as of a date (the as-of header is set). */
public class AuthorizeNotAsOf {
    /** The header a screen showing the sheet as of a date sends with every request. */
    public static final String AS_OF_HEADER = "X-As-Of";

    public void authorize(@HttpHeaderParameter(AS_OF_HEADER) String asOf) throws AsOfRefusedException {
        check(asOf);
    }

    static void check(String asOf) throws AsOfRefusedException {
        if (asOf != null && !asOf.isBlank()) {
            throw new AsOfRefusedException();
        }
    }
}
