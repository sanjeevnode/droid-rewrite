package com.sanjeevnode.droid_rewrite.data.local.datastore

/**
 * The app's encrypted stores. [storeName] is also the encryption's associated data, so it must never
 * change for an existing store; [fileName] is the file inside `filesDir/datastore/`.
 */
enum class LocalStore(val storeName: String) {
    SETTINGS("settings"),
    API_KEYS("keys"),
    PERSONALITIES("personalities"),
    HISTORY("history"),
    MODEL_CACHE("models"),
    MODEL_QUIRKS("quirks"),
    ;

    val fileName: String get() = "$storeName$FILE_SUFFIX"

    companion object {
        const val FILE_SUFFIX = ".enc"
    }
}
