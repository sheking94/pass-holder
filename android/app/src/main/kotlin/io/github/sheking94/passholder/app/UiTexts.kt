package io.github.sheking94.passholder.app

/** Texts shown by more than one screen. Error texts are in ErrorMessages.kt. */
object UiTexts {
    const val UNLOCK_TITLE = "Odblokuj PassHolder"
    const val SEARCH_TITLE = "Szukaj w PassHolder"
    const val PASSWORDS_DIFFER = "Hasła się różnią"
    const val NO_FILE_PICKER = "Na telefonie nie ma aplikacji do wyboru plików."
    const val MASTER_PASSWORD = "Hasło główne"

    /** The status after copying a plain value; [label] ("login", "e-mail"…) is used as given. */
    fun copied(label: String) = "Skopiowano $label."

    /** The status after copying a secret, which the clipboard drops after [SecureClipboard.CLEAR_AFTER_MINUTES]. */
    fun copiedSecret(label: String) = "Skopiowano $label. Schowek zostanie wyczyszczony za ${SecureClipboard.CLEAR_AFTER_MINUTES} min."
}
