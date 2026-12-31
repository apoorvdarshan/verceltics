package com.apoorvdarshan.verceltics.data.cloudflare.storage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SqlStatementTest {
    @Test
    fun oneReadingStatementIsRead() {
        listOf(
            "SELECT * FROM users",
            "  \n\tselect 1;  ",
            "EXPLAIN QUERY PLAN SELECT 1",
            "-- count rows\nSELECT count(*) FROM t;",
            "/* a; b */ SELECT 1; -- done",
            "SELECT/**/1",
            "SELECT name FROM t WHERE note = 'a; DELETE FROM t';",
            "SELECT 'it''s; fine'",
            "SELECT \"odd;name\", `odd;name`, [odd;name] FROM t",
            "SELECT '-- not a comment; still text'",
        ).forEach { assertTrue(it, isReadOnlySql(it)) }
    }

    @Test
    fun everythingElseIsAWrite() {
        listOf(
            "",
            "  ;  ",
            "-- nothing here",
            "DELETE FROM users",
            "INSERT INTO t SELECT * FROM u",
            "PRAGMA user_version = 3",
            "WITH old AS (SELECT 1) DELETE FROM t",
            "SELECT 1; DROP TABLE users",
            "SELECT 1; -- ok\nDROP TABLE users;",
            "SELECT 1; /* ok */ DROP TABLE users;",
            "SELECT 1 -- hidden\r; DROP TABLE users;\n; DROP TABLE users",
            "SELECT ''; DROP TABLE users; --'",
            "SELECT 'unfinished; DROP TABLE users",
            "SELECT 1 /* unfinished",
            "SELECTED",
            "SELECT_INTO x",
        ).forEach { assertFalse(it, isReadOnlySql(it)) }
    }
}
