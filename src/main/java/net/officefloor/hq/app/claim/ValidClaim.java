package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A checked add or edit of a claim; a null date means the sheet's today; corrects is null unless the claim is a correction; ref is the external reference, trimmed, null for none; tags are normalised (trimmed, lower-cased, without repeats, sorted, comma separated), null for none. */
public record ValidClaim(String sheetId, String user, BigDecimal amount, LocalDate date, String note, String corrects, String ref, String tags) {
}
