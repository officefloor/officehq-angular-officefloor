package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** A crew on a sheet: a name (trimmed, unique on the sheet), its lead (a person's id) and its place in
 *  the order crews were added. */
@Embeddable
public class Crew {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "lead_id", nullable = false)
    private Long leadId;

    @Column(name = "seq", nullable = false)
    private int seq;

    protected Crew() {
    }

    public Crew(String name, Long leadId, int seq) {
        this.name = name;
        this.leadId = leadId;
        this.seq = seq;
    }

    public String getName() {
        return name;
    }

    public Long getLeadId() {
        return leadId;
    }

    void setLeadId(Long leadId) {
        this.leadId = leadId;
    }

    public int getSeq() {
        return seq;
    }
}
