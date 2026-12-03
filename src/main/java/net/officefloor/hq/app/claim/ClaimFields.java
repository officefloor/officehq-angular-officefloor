package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A claim's fields once validated; date is null when it is to default to the sheet's today; corrects is
 * the number of the claim a correction (negative amount) corrects, null for any other claim; ref is its
 * external reference (trimmed), null for none; tags its tags sorted and comma separated, null for none.
 */
public record ClaimFields(BigDecimal amount, LocalDate date, String note, String corrects, String ref, String tags) {
    public ClaimFields(BigDecimal amount, LocalDate date, String note) {
        this(amount, date, note, null, null, null);
    }

    public ClaimFields(BigDecimal amount, LocalDate date, String note, String corrects, String ref) {
        this(amount, date, note, corrects, ref, null);
    }

    /** Each of these tags (none when null). */
    public java.util.List<String> tagList() {
        return tags == null ? java.util.List.of() : java.util.List.of(tags.split(","));
    }

    /** The same fields dated. */
    public ClaimFields dated(LocalDate on) {
        return new ClaimFields(amount, on, note, corrects, ref, tags);
    }

    /** Whether these are a correction's: a negative amount. */
    public boolean correction() {
        return amount.signum() < 0;
    }
}
