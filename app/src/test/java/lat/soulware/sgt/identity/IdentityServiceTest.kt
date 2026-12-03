package lat.soulware.sgt.identity

import lat.soulware.sgt.identity.application.IdentityService
import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.identity.domain.ports.IdentityProvider
import lat.soulware.sgt.shared.domain.FailureReason
import lat.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityServiceTest {
    private fun agent(vararg roles: String) = FieldAgent("id", "María Cortés", "mcortes", roles.toSet(), 3600)

    private class FakeProvider(private val me: Outcome<FieldAgent>) : IdentityProvider {
        var signedOut = false
        override suspend fun currentAgent() = me
        override suspend fun clearSession() {
            signedOut = true
        }
    }

    @Test
    fun `resolves a signed-in field agent`() = runTest {
        val service = IdentityService(FakeProvider(Outcome.Success(agent("field-agent"))))
        assertEquals(Outcome.Success(agent("field-agent")), service.resolveAgent())
        assertEquals("María", service.agent.value?.firstName)
    }

    @Test
    fun `turns away someone who is no field agent, ending their session`() = runTest {
        val provider = FakeProvider(Outcome.Success(agent("general-management-assistant")))
        val service = IdentityService(provider)
        assertEquals(Outcome.Failure(FailureReason.NotAllowed), service.resolveAgent())
        assertTrue(provider.signedOut)
        assertNull(service.agent.value)
    }

    @Test
    fun `clears the local user and the stored session at sign out`() = runTest {
        val provider = FakeProvider(Outcome.Success(agent("field-agent")))
        val service = IdentityService(provider)
        service.resolveAgent()
        service.signOut()
        assertTrue(provider.signedOut)
        assertNull(service.agent.value)
    }

    @Test
    fun `knows nobody once the session has ended`() = runTest {
        val service = IdentityService(FakeProvider(Outcome.Failure(FailureReason.SessionEnded)))
        assertEquals(Outcome.Failure(FailureReason.SessionEnded), service.resolveAgent())
        assertNull(service.agent.value)
    }
}
