package net.officefloor.hq.app.period;

/** The body of an action on a period: the action (close) and who takes it. */
public record PeriodActionRequest(String action, String user) {
}
