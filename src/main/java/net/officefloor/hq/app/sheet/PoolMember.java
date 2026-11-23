package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/** A member of a pool: a person on the sheet, their share percent (two decimals) and their place in
 *  the order members were added. */
@Embeddable
public class PoolMember {

    @Column(name = "pool_name", nullable = false)
    private String pool;

    @Column(name = "person_id", nullable = false)
    private Long personId;

    @Column(name = "share", nullable = false, precision = 5, scale = 2)
    private BigDecimal share;

    @Column(name = "seq", nullable = false)
    private int seq;

    protected PoolMember() {
    }

    public PoolMember(String pool, Long personId, BigDecimal share, int seq) {
        this.pool = pool;
        this.personId = personId;
        this.share = share;
        this.seq = seq;
    }

    public String getPool() {
        return pool;
    }

    public Long getPersonId() {
        return personId;
    }

    public BigDecimal getShare() {
        return share;
    }

    public int getSeq() {
        return seq;
    }
}
