package net.officefloor.hq.app.person;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** One of a person's dated terms: in force from its from-date until the person's next dated terms
 *  take over; null terms mean none of their own (the grade's or the sheet's). */
@Embeddable
public class PersonTerms {

    @Column(name = "from_date", nullable = false)
    private LocalDate from;

    @Column(name = "terms")
    private Integer terms;

    protected PersonTerms() {
    }

    public PersonTerms(LocalDate from, Integer terms) {
        this.from = from;
        this.terms = terms;
    }

    public LocalDate getFrom() {
        return from;
    }

    public Integer getTerms() {
        return terms;
    }
}
