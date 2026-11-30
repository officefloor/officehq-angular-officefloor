package net.officefloor.hq.app.period;

/** A checked undo of the sheet's last rollover: who asks and the rollover to take back. */
public record ValidRolloverUndo(String user, RolloverRecord rollover) {
}
