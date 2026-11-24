package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** One policy version: made by a change to a policy setting, in force from that change's from-date
 *  (null: always). Its number is its place in the order versions were made. It keeps the key of the
 *  setting changed and the value it was set to (null: cleared). */
@Embeddable
public class PolicyVersion {

    @Column(name = "from_date")
    private LocalDate from;

    @Column(name = "setting_key")
    private String key;

    @Column(name = "setting_value")
    private String value;

    protected PolicyVersion() {
    }

    public PolicyVersion(LocalDate from, String key, String value) {
        this.from = from;
        this.key = key;
        this.value = value;
    }

    public LocalDate getFrom() {
        return from;
    }

    public String getKey() {
        return key;
    }

    public String getValue() {
        return value;
    }
}
