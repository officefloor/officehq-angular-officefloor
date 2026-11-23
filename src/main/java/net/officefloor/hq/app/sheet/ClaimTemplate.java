package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/** A claim template on a sheet: a name (trimmed, unique on the sheet), an amount and a note. A claim
 *  made from it copies the amount and note at that moment; later changes do not alter the claim. */
@Embeddable
public class ClaimTemplate {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "note", nullable = false)
    private String note;

    protected ClaimTemplate() {
    }

    public ClaimTemplate(String name, BigDecimal amount, String note) {
        this.name = name;
        this.amount = amount;
        this.note = note;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getNote() {
        return note;
    }
}
