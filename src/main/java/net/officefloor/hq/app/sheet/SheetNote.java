package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** A note on a sheet: its text, the user who added it and the sheet's today when it was added. */
@Embeddable
public class SheetNote {

    @Column(name = "text", nullable = false)
    private String text;

    @Column(name = "added_by", nullable = false)
    private String addedBy;

    @Column(name = "added_on", nullable = false)
    private LocalDate addedOn;

    protected SheetNote() {
    }

    public SheetNote(String text, String addedBy, LocalDate addedOn) {
        this.text = text;
        this.addedBy = addedBy;
        this.addedOn = addedOn;
    }

    public String getText() {
        return text;
    }

    public String getAddedBy() {
        return addedBy;
    }

    public LocalDate getAddedOn() {
        return addedOn;
    }

    /** As the sheet shows it: {@code <sheet's today when added> <user>: <text>}. */
    public String line() {
        return addedOn + " " + addedBy + ": " + text;
    }
}
