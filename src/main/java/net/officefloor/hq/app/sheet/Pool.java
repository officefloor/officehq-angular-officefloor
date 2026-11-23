package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** A pool on a sheet: a name (trimmed, unique on the sheet) and its place in the order pools were added. */
@Embeddable
public class Pool {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "seq", nullable = false)
    private int seq;

    protected Pool() {
    }

    public Pool(String name, int seq) {
        this.name = name;
        this.seq = seq;
    }

    public String getName() {
        return name;
    }

    public int getSeq() {
        return seq;
    }
}
