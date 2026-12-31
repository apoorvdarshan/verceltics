package com.apoorvdarshan.verceltics.data.account

import com.apoorvdarshan.verceltics.domain.Workspace
import kotlin.coroutines.cancellation.CancellationException

/**
 * Free includes one connected account in each workspace; Pro has no limit (`docs/free-and-pro.md`).
 *
 * A gateway asks before it saves an account it doesn't know yet, once the provider has accepted the
 * credentials. Accounts that are already saved are never limited: they stay, and they can be updated.
 */
class AccountLimit(
    private val hasPro: suspend () -> Boolean,
    private val countAccounts: suspend (Workspace) -> Int,
) {
    /** Shows the paywall and returns whether it ended with Pro. The app shell sets it while it is on screen. */
    @Volatile
    var askForPro: (suspend () -> Boolean)? = null

    suspend fun hasRoom(workspace: Workspace): Boolean = countAccounts(workspace) == 0 || checkPro()

    /** Returns once [workspace] can take another account, if need be after a purchase. */
    suspend fun requireRoom(workspace: Workspace) {
        if (!hasRoom(workspace) && askForPro?.invoke() != true) throw AccountLimitException(workspace)
    }

    private suspend fun checkPro(): Boolean = try {
        hasPro()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        false
    }

    companion object {
        val Unlimited = AccountLimit(hasPro = { true }, countAccounts = { 0 })
    }
}

/**
 * The saved account that takes over the token of [candidate], because there is no room for another
 * account of the same Vercel user. Null when the token is already saved or can get its own account.
 */
internal suspend fun AccountLimit.vercelAccountToReplace(saved: VercelAccounts, candidate: VercelAccount): String? {
    if (saved.findByToken(candidate.token) != null || hasRoom(Workspace.HOSTING)) return null
    saved.accounts.firstOrNull { it.vercelUserId == candidate.vercelUserId }?.let { return it.id }
    requireRoom(Workspace.HOSTING)
    return null
}

/** The connection was valid but not saved, because the workspace already has its free account. */
class AccountLimitException(workspace: Workspace) : Exception(
    "Free includes one ${accountKind(workspace)} account. Get Pro to add another, or remove the one you have.",
)

private fun accountKind(workspace: Workspace): String = when (workspace) {
    Workspace.HOSTING -> "hosting"
    Workspace.REGISTRARS -> "registrar"
    Workspace.SITES -> "site"
}
