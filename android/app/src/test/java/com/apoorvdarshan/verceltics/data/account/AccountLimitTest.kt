package com.apoorvdarshan.verceltics.data.account

import com.apoorvdarshan.verceltics.domain.Workspace
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal const val FREE_HOSTING_LIMIT = "Free includes one hosting account. Get Pro to add another, or remove the one you have."
internal const val FREE_SITE_LIMIT = "Free includes one site account. Get Pro to add another, or remove the one you have."

/** The limit of someone without Pro, for gateway tests. [connected] counts the workspace's accounts. */
internal fun freeLimit(connected: suspend () -> Int) = AccountLimit(hasPro = { false }, countAccounts = { connected() })

class AccountLimitTest {
    @Test
    fun freeHasRoomForOneAccountInEachWorkspace() = runTest {
        val limit = AccountLimit(hasPro = { false }, countAccounts = { if (it == Workspace.HOSTING) 1 else 0 })

        assertFalse(limit.hasRoom(Workspace.HOSTING))
        assertTrue(limit.hasRoom(Workspace.REGISTRARS))
        assertTrue(limit.hasRoom(Workspace.SITES))
    }

    @Test
    fun proHasNoLimitAndIsNeverAskedToBuy() = runTest {
        val limit = AccountLimit(hasPro = { true }, countAccounts = { 12 })
        limit.askForPro = { error("Pro users never see the paywall") }

        limit.requireRoom(Workspace.SITES)
    }

    @Test
    fun aPurchaseMakesRoomAndClosingThePaywallDoesNot() = runTest {
        val limit = freeLimit { 1 }
        limit.askForPro = { true }
        limit.requireRoom(Workspace.HOSTING)

        limit.askForPro = { false }
        assertEquals(FREE_HOSTING_LIMIT, refusal(limit, Workspace.HOSTING))
    }

    @Test
    fun withoutAnAppShellTheLimitStillHolds() = runTest {
        assertEquals(
            "Free includes one registrar account. Get Pro to add another, or remove the one you have.",
            refusal(freeLimit { 1 }, Workspace.REGISTRARS),
        )
        assertEquals(FREE_SITE_LIMIT, refusal(freeLimit { 3 }, Workspace.SITES))
    }

    @Test
    fun aFailedProCheckAsksInsteadOfFailing() = runTest {
        var asked = 0
        val limit = AccountLimit(hasPro = { throw IOException("offline") }, countAccounts = { 1 })
        limit.askForPro = { asked++; true }

        limit.requireRoom(Workspace.HOSTING)

        assertEquals(1, asked)
    }

    @Test
    fun aNewTokenOfTheSameVercelUserReplacesTheSavedOneOnlyWithoutRoom() = runTest {
        val saved = VercelAccounts.EMPTY.connect(vercel("local", "user-1", "old"), nowMillis = 1L)
        val free = freeLimit { 1 }

        assertNull("The same token is always an update.", free.vercelAccountToReplace(saved, vercel("new", "user-1", "old")))
        assertEquals("local", free.vercelAccountToReplace(saved, vercel("new", "user-1", "rotated")))
        assertNull("Pro keeps one account per token.", AccountLimit.Unlimited.vercelAccountToReplace(saved, vercel("new", "user-1", "rotated")))
        assertTrue(runCatching { free.vercelAccountToReplace(saved, vercel("new", "user-2", "other")) }.exceptionOrNull() is AccountLimitException)

        free.askForPro = { true }
        assertNull("After a purchase it is added.", free.vercelAccountToReplace(saved, vercel("new", "user-2", "other")))
    }

    @Test
    fun aReplacedVercelTokenKeepsItsAccount() {
        val saved = VercelAccounts.EMPTY.connect(vercel("local", "user-1", "old"), nowMillis = 1L)

        val updated = saved.connect(vercel("new", "user-1", "rotated"), nowMillis = 2L, replacedAccountId = "local")

        assertEquals(listOf("local"), updated.accounts.map(VercelAccount::id))
        assertEquals(SecretValue.of("rotated"), updated.active?.token)
        assertEquals(1L, updated.active?.createdAtMillis)
    }

    private suspend fun refusal(limit: AccountLimit, workspace: Workspace): String? =
        runCatching { limit.requireRoom(workspace) }.exceptionOrNull().let { (it as AccountLimitException).message }

    private fun vercel(id: String, userId: String, token: String) = VercelAccount(
        id = id,
        displayName = "Juniper",
        email = null,
        token = SecretValue.of(token),
        vercelUserId = userId,
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
    )
}
