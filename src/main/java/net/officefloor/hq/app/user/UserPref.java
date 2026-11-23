package net.officefloor.hq.app.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A user's own preferences, kept by user name across every sheet: the locale figures are shown in. */
@Entity
@Table(name = "user_pref")
public class UserPref {

    public static final String EN = "en";
    public static final String DE = "de";

    @Id
    @Column(name = "user_name", nullable = false)
    private String user;

    @Column(nullable = false)
    private String locale;

    protected UserPref() {
    }

    public UserPref(String user, String locale) {
        this.user = user;
        this.locale = locale;
    }

    public String getLocale() {
        return locale;
    }

    public void setLocale(String locale) {
        this.locale = locale;
    }
}
