package net.officefloor.hq.app.setting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The role a sheet assigns to a user name: clerk, steward, viewer or restricted. A name with none is a clerk. */
@Entity
@Table(name = "sheet_role")
public class SheetRole {

    public static final String CLERK = "clerk";
    public static final String STEWARD = "steward";
    /** Sees every screen and figure and can change nothing. */
    public static final String VIEWER = "viewer";
    /** Acts as a clerk, but sees on the people list only their own person and the people of the
     *  crews that person leads or belongs to; every other figure is still over the whole sheet. */
    public static final String RESTRICTED = "restricted";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(name = "user_name", nullable = false)
    private String user;

    @Column(nullable = false)
    private String role;

    protected SheetRole() {
    }

    public SheetRole(String sheetId, String user, String role) {
        this.sheetId = sheetId;
        this.user = user;
        this.role = role;
    }

    public String getUser() {
        return user;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
