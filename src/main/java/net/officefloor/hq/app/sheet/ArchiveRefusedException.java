package net.officefloor.hq.app.sheet;

/** Only a steward may archive the sheet. */
public class ArchiveRefusedException extends Exception {
    public ArchiveRefusedException() {
        super("Only a steward may archive the sheet");
    }
}
