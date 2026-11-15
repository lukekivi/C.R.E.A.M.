package com.lucaskivi.cream.screens.home

import com.lucaskivi.cream.data.model.User
import com.lucaskivi.cream.screens.home.components.ProfileSection
import com.lucaskivi.cream.screens.home.components.ProfileSectionData

/**
 * Converts domain models into what the home screen shows.
 */
class HomeUiTransformer {

    /**
     * Returns what [ProfileSection] shows for [user].
     *
     * @param user The signed-in user, or null if none.
     */
    fun toProfileSectionData(
        user: User?,
    ): ProfileSectionData =
        ProfileSectionData(
            initial = user.toInitial(),
            name = user.toName(),
        )

    /**
     * Returns the uppercase first character of the display name, falling back to the email, and
     * then to [MISSING_INITIAL].
     */
    private fun User?.toInitial(): String =
        (this?.displayName?.firstOrNull() ?: this?.email?.firstOrNull())
            ?.uppercaseChar()
            ?.toString()
            ?: MISSING_INITIAL

    /**
     * Returns the display name, falling back to the email, and then to [MISSING_NAME].
     */
    private fun User?.toName(): String =
        this?.displayName ?: this?.email ?: MISSING_NAME

    companion object {
        /**
         * Avatar initial shown when the user has neither a display name nor an email.
         */
        private const val MISSING_INITIAL = "?"

        /**
         * Welcome name shown when the user has neither a display name nor an email.
         */
        private const val MISSING_NAME = "there"
    }
}
