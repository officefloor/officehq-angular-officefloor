package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** A member of a crew: a person on the sheet (not the crew's lead) and their place in the order members
 *  were added. */
@Embeddable
public class CrewMember {

    @Column(name = "crew_name", nullable = false)
    private String crew;

    @Column(name = "person_id", nullable = false)
    private Long personId;

    @Column(name = "seq", nullable = false)
    private int seq;

    protected CrewMember() {
    }

    public CrewMember(String crew, Long personId, int seq) {
        this.crew = crew;
        this.personId = personId;
        this.seq = seq;
    }

    public String getCrew() {
        return crew;
    }

    public Long getPersonId() {
        return personId;
    }

    public int getSeq() {
        return seq;
    }
}
