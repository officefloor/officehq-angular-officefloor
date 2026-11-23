package net.officefloor.hq.app.sheet;

/** The sheet may not be archived: the user is not a steward, or it is archived already. */
public class ArchiveRefusedException extends Exception {

    public ArchiveRefusedException(String message) {
        super(message);
    }
}
