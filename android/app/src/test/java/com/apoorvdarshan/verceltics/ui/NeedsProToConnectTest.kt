package com.apoorvdarshan.verceltics.ui

import com.apoorvdarshan.verceltics.domain.IntegrationCatalog
import com.apoorvdarshan.verceltics.domain.Workspace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeedsProToConnectTest {
    @Test
    fun theFirstAccountOfEveryWorkspaceIsFree() {
        Workspace.entries.forEach { workspace ->
            val elsewhere = IntegrationCatalog.all.filter { it.workspace != workspace }.map { it.id }.toSet()
            IntegrationCatalog.providers(workspace).forEach { provider ->
                assertFalse(provider.displayName, needsProToConnect(provider, emptySet()))
                assertFalse(provider.displayName, needsProToConnect(provider, elsewhere))
            }
        }
    }

    @Test
    fun anotherProviderInTheSameWorkspaceNeedsProAndTheConnectedOneStillOpens() {
        Workspace.entries.forEach { workspace ->
            val providers = IntegrationCatalog.providers(workspace)
            val connected = setOf(providers.first().id)

            assertEquals(providers.drop(1), providers.filter { needsProToConnect(it, connected) })
        }
        assertTrue(needsProToConnect(IntegrationCatalog.providers(Workspace.HOSTING)[1], setOf("vercel", "gandi")))
    }
}
