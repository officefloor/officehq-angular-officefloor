package net.officefloor.hq.app.statement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** A statement taken of a person: the sheet's today when taken, their due-total then and how many
 *  of their claims counted. */
@Entity
@Table(name = "statement")
public class Statement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(name = "person_id", nullable = false)
    private Long personId;

    @Column(name = "taken_on", nullable = false)
    private LocalDate takenOn;

    /** The person's due-total when taken, as shown (e.g. "3.02", or "n/a"). */
    @Column(name = "due_total", nullable = false)
    private String dueTotal;

    @Column(nullable = false)
    private int claims;

    /** The sheet's today when the statement was made (null for one made before this was kept). */
    @Column(name = "made_on")
    private LocalDate madeOn;

    protected Statement() {
    }

    public Statement(String sheetId, Long personId, LocalDate takenOn, String dueTotal, int claims) {
        this.sheetId = sheetId;
        this.personId = personId;
        this.takenOn = takenOn;
        this.dueTotal = dueTotal;
        this.claims = claims;
    }

    /** A statement dated {@code takenOn}, made while the sheet's today was {@code madeOn}. */
    public Statement(String sheetId, Long personId, LocalDate takenOn, String dueTotal, int claims, LocalDate madeOn) {
        this(sheetId, personId, takenOn, dueTotal, claims);
        this.madeOn = madeOn;
    }

    /** A copy of this statement, for the person on the sheet (a new statement, taken after any existing). */
    public Statement copyFor(String sheetId, Long personId) {
        return new Statement(sheetId, personId, takenOn, dueTotal, claims, madeOn);
    }

    public Long getId() {
        return id;
    }

    public Long getPersonId() {
        return personId;
    }

    public LocalDate getTakenOn() {
        return takenOn;
    }

    public String getDueTotal() {
        return dueTotal;
    }

    public int getClaims() {
        return claims;
    }

    /** The day the statement was made (the sheet's today then); its date when that was not kept. */
    public LocalDate getMadeOn() {
        return madeOn != null ? madeOn : takenOn;
    }
}
