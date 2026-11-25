package net.officefloor.hq.app.sheet;

/** One line of a paste: the name of the person (trimmed) and the claim validated by the claim form's rules. */
public record PastedClaim(String name, ValidClaim claim) {
}
