package net.officefloor.hq.app.user;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPrefRepository extends JpaRepository<UserPref, String> {

    /** The user's locale, en when they never chose one. */
    default String localeOf(String user) {
        return findById(user).map(UserPref::getLocale).orElse(UserPref.EN);
    }
}
