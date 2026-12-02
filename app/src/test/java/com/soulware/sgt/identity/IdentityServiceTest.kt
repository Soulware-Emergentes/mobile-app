package com.soulware.sgt.identity

import com.soulware.sgt.identity.application.IdentityService
import com.soulware.sgt.identity.domain.model.FieldAgent
import com.soulware.sgt.identity.domain.model.SignInFailure
import com.soulware.sgt.identity.domain.model.SignInStep
import com.soulware.sgt.identity.domain.ports.IdentityProvider
import com.soulware.sgt.identity.presentation.AuthRedirects
import com.soulware.sgt.shared.domain.FailureReason
import com.soulware.sgt.shared.domain.Outcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityServiceTest {

    private fun agent(vararg roles: String) = FieldAgent("id", "María Cortés", "mcortes", roles.toSet(), 3600)

    private class FakeProvider(var me: Outcome<FieldAgent>, var afterAnswer: SignInStep = SignInStep.SignedIn) : IdentityProvider {
        var signedOut = false
        override suspend fun startSignIn(): SignInStep = SignInStep.OpenInBrowser("https://staff/authorize")
        override suspend fun continueSignIn(callbackQuery: String) = afterAnswer
        override suspend fun currentAgent() = me
        override suspend fun signOut(): String? {
            signedOut = true
            return "https://staff/logout"
        }
    }

    @Test
    fun `signs a field agent in and remembers who they are`() = runTest {
        val service = IdentityService(FakeProvider(Outcome.Success(agent("field-agent"))))

        val step = service.continueSignIn("code=x&state=y")

        assertEquals(SignInStep.SignedIn, step)
        assertEquals("María", service.agent.value?.firstName)
    }

    @Test
    fun `turns away someone who is no field agent, ending their session`() = runTest {
        val provider = FakeProvider(Outcome.Success(agent("general-management-assistant")))
        val service = IdentityService(provider)

        val step = service.continueSignIn("code=x&state=y")

        assertEquals(SignInStep.Failed(SignInFailure.NOT_A_FIELD_AGENT), step)
        assertTrue(provider.signedOut)
        assertNull(service.agent.value)
    }

    @Test
    fun `goes on to the next page in staff while the sign-in is not over`() = runTest {
        val service = IdentityService(FakeProvider(Outcome.Failure(FailureReason.SessionEnded), SignInStep.OpenInBrowser("https://staff/silent")))

        assertEquals(SignInStep.OpenInBrowser("https://staff/silent"), service.continueSignIn("code=x&state=y"))
    }

    @Test
    fun `knows nobody once the session has ended`() = runTest {
        val service = IdentityService(FakeProvider(Outcome.Failure(FailureReason.SessionEnded)))

        assertEquals(Outcome.Failure(FailureReason.SessionEnded), service.resolveAgent())
        assertNull(service.agent.value)
    }

    @Test
    fun `takes only the app's own deep links, each once`() {
        val redirects = AuthRedirects("lat.soulware.sgt")

        assertFalse(redirects.deliver("https://example.com/callback?code=x"))
        assertTrue(redirects.deliver("lat.soulware.sgt://callback?code=x&state=y"))

        assertEquals(AuthRedirects.Redirect.SignInAnswer("code=x&state=y"), redirects.take())
        assertNull(redirects.take())
    }
}
