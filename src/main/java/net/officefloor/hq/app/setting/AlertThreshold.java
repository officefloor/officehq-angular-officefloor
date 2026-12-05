package net.officefloor.hq.app.setting;

/** The alert threshold once read and checked, in cents: a due-total crossing above it is alerted; null: off. */
public record AlertThreshold(Long cents) {
}
