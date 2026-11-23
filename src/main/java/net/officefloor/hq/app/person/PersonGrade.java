package net.officefloor.hq.app.person;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** One of a person's grades, in force from its from-date (null: from the beginning of time) until the
 *  person's next grade takes over. */
@Embeddable
public class PersonGrade {

    @Column(name = "from_date")
    private LocalDate from;

    @Column(nullable = false)
    private String grade;

    protected PersonGrade() {
    }

    public PersonGrade(LocalDate from, String grade) {
        this.from = from;
        this.grade = grade;
    }

    public LocalDate getFrom() {
        return from;
    }

    public String getGrade() {
        return grade;
    }
}
