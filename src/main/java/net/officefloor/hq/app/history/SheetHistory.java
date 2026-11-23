package net.officefloor.hq.app.history;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** The sheet's state at the end of a day (the sheet's today {@link #getHeldOn}): every change made while
 *  the sheet's today was that date, and every one before it. Written when the sheet's today moves on. */
@Entity
@Table(name = "sheet_history")
public class SheetHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(name = "held_on", nullable = false)
    private LocalDate heldOn;

    @Lob
    @Column(nullable = false)
    private String state;

    protected SheetHistory() {
    }

    public SheetHistory(String sheetId, LocalDate heldOn, String state) {
        this.sheetId = sheetId;
        this.heldOn = heldOn;
        this.state = state;
    }

    public LocalDate getHeldOn() {
        return heldOn;
    }

    public String getState() {
        return state;
    }
}
