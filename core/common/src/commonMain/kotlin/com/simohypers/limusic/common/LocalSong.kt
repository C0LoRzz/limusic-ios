package com.simohypers.limusic.common

/**
 * A music file that was already on the phone plays under this prefix plus its path, as on the
 * computer. The id is a path: it never goes to YouTube, a room, a linked device or Discord.
 */
const val LOCAL_SONG = "LOCAL:"

fun String.isLocalSong(): Boolean = startsWith(LOCAL_SONG)

/** "A feat. B" is filed under A, so an artist's guests don't split their songs. */
fun String.primaryArtist(): String = split(FEATURING, limit = 2).first().trim().ifEmpty { this }

private val FEATURING = Regex(""" (?:feat\.|feat |ft\.|ft |featuring )""", RegexOption.IGNORE_CASE)

// A persisted queue must never resolve an absolute path or leave Documents/ImportedAudio.
private val IMPORTED_FILE = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}[.][a-z0-9]{1,10}")

fun isImportedFilename(name: String): Boolean = IMPORTED_FILE.matches(name)
