package com.apoorvdarshan.verceltics.data.cloudflare.storage

/** Whether [sql] is one statement that only reads. Anything unclear counts as a write. */
internal fun isReadOnlySql(sql: String): Boolean {
    val keyword = singleSqlStatement(sql)?.trimStart()?.takeWhile { it.isLetterOrDigit() || it == '_' }
    return keyword.equals("SELECT", ignoreCase = true) || keyword.equals("EXPLAIN", ignoreCase = true)
}

/** [sql] without comments and its closing semicolon, or null when it is unfinished or holds a second statement. */
private fun singleSqlStatement(sql: String): String? {
    val statement = StringBuilder()
    var hasEnded = false
    var index = 0
    while (index < sql.length) {
        val character = sql[index]
        when {
            // SQLite ends a line comment only at \n, never at another line separator.
            sql.startsWith("--", index) -> {
                index = sql.indexOfOrNull("\n", index) ?: sql.length
                statement.append(' ')
            }
            sql.startsWith("/*", index) -> {
                index = (sql.indexOfOrNull("*/", index + 2) ?: return null) + 2
                statement.append(' ')
            }
            character.isWhitespace() -> {
                index++
                statement.append(' ')
            }
            hasEnded -> return null
            character == ';' -> {
                index++
                hasEnded = true
            }
            character in SQL_QUOTES -> {
                // A doubled quote inside the text reads as two quoted parts, which is fine here.
                val end = (sql.indexOfOrNull(SQL_QUOTES.getValue(character), index + 1) ?: return null) + 1
                statement.append(sql, index, end)
                index = end
            }
            else -> {
                index++
                statement.append(character)
            }
        }
    }
    return statement.toString()
}

private val SQL_QUOTES = mapOf('\'' to "'", '"' to "\"", '`' to "`", '[' to "]")

private fun String.indexOfOrNull(text: String, startIndex: Int): Int? = indexOf(text, startIndex).takeIf { it >= 0 }
