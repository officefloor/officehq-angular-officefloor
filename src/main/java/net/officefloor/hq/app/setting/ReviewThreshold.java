package net.officefloor.hq.app.setting;

/** A review threshold once read and checked, in cents: a claim whose due is above the one on its date goes to REVIEW when opened; null: none. */
public record ReviewThreshold(Long cents) {
}
