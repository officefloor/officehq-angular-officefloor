package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated add or change of a claim. {@code date} is null when the sheet's today applies; {@code corrects} is the claim number a negative amount corrects, else null; {@code ref} is the trimmed external reference, null when blank; {@code tags} the claim's tags, sorted and comma separated, null when none. */
public record ClaimChange(String sheetId, String user, BigDecimal amount, LocalDate date, String note, String corrects, String ref, String tags) {
}
