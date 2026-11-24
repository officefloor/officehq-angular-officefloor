package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** One policy version: made by a change to a policy setting, in force from that change's from-date
 *  (null: always). Its number is its place in the order versions were made. */
@Embeddable
public class PolicyVersion {

    @Column(name = "from_date")
    private LocalDate from;

    protected PolicyVersion() {
    }

    public PolicyVersion(LocalDate from) {
        this.from = from;
    }

    public LocalDate getFrom() {
        return from;
    }
}
