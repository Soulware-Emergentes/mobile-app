package lat.soulware.sgt.identity.infrastructure

import android.util.AtomicFile
import lat.soulware.sgt.identity.application.StaffResource
import lat.soulware.sgt.identity.domain.model.FieldAgent
import lat.soulware.sgt.shared.infrastructure.config.AppConfig
import lat.soulware.sgt.shared.infrastructure.security.KeystoreCipher
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException

@Serializable
internal class AccessGrant(val token: String, val audience: String, val expiresAt: Long) {
    fun isUsableFor(expectedAudience: String, now: Long): Boolean =
        audience == expectedAudience && expiresAt > now
}

@Serializable
internal class StaffSession(
    val issuer: String,
    val clientId: String,
    val subject: String,
    val name: String,
    val username: String?,
    val roles: Set<String>,
    val idToken: String,
    val sgt: AccessGrant,
    val beneficiaries: AccessGrant? = null,
) {
    fun agent(now: Long): FieldAgent =
        FieldAgent(subject, name, username, roles, ((sgt.expiresAt - now) / 1_000).coerceAtLeast(0))

    fun withBeneficiaries(grant: AccessGrant?): StaffSession =
        StaffSession(issuer, clientId, subject, name, username, roles, idToken, sgt, grant)
}

internal interface SessionPersistence {
    fun read(): StaffSession?
    fun write(session: StaffSession)
    fun clear()
}

internal class ApiSession(
    val session: StaffSession?,
    val grant: AccessGrant?,
    val resource: StaffResource,
)

/** Keeping the file under noBackupFilesDir excludes it from backup and device transfer. */
internal class EncryptedStaffSessionFile(file: File, private val cipher: KeystoreCipher) : SessionPersistence {
    private val atomic = AtomicFile(file)

    override fun read(): StaffSession? {
        val sealed = try {
            atomic.readFully()
        } catch (_: FileNotFoundException) {
            return null
        }
        return Json.decodeFromString<StaffSession>(cipher.decrypt(sealed).decodeToString())
    }

    override fun write(session: StaffSession) {
        val sealed = cipher.encrypt(Json.encodeToString(session).encodeToByteArray())
        val stream = atomic.startWrite()
        try {
            stream.write(sealed)
            atomic.finishWrite(stream)
        } catch (failure: Exception) {
            atomic.failWrite(stream)
            throw failure
        }
    }

    override fun clear() = atomic.delete()
}

/** Synchronizes token updates with API calls and ignores a 401 from an older session. */
internal class StaffSessionStore(
    private val config: AppConfig,
    private val persistence: SessionPersistence,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var loaded = false
    private var session: StaffSession? = null

    @Synchronized
    fun snapshot(): StaffSession? {
        if (!loaded) {
            loaded = true
            session = runCatching { persistence.read() }
                .onFailure { persistence.clear() }
                .getOrNull()
                ?.takeIf { it.issuer == config.issuer.toString() && it.clientId == config.clientId }
        }
        return session
    }

    @Synchronized
    fun agent(): FieldAgent? {
        val active = snapshot() ?: return null
        return if (active.sgt.isUsableFor(config.sgtAudience, now())) {
            active.agent(now())
        } else {
            clear()
            null
        }
    }

    @Synchronized
    fun start(newSession: StaffSession) {
        persistence.write(newSession)
        loaded = true
        session = newSession
    }

    @Synchronized
    fun authorizeBeneficiaries(subject: String, grant: AccessGrant): Boolean {
        val active = snapshot()?.takeIf { it.subject == subject && it.sgt.isUsableFor(config.sgtAudience, now()) }
            ?: return false
        start(active.withBeneficiaries(grant))
        return true
    }

    @Synchronized
    fun authorization(resource: StaffResource): ApiSession {
        val instant = now()
        val active = snapshot()
        if (active == null || !active.sgt.isUsableFor(config.sgtAudience, instant)) {
            return ApiSession(active, null, StaffResource.SGT)
        }
        val grant = active.grant(resource)?.takeIf { it.isUsableFor(config.audience(resource), instant) }
        return ApiSession(active, grant, resource)
    }

    @Synchronized
    fun invalidate(resource: StaffResource, captured: StaffSession?): Boolean {
        val current = snapshot()
        if (captured == null || current == null || current.sgt !== captured.sgt) return false
        return when (resource) {
            StaffResource.SGT -> {
                clear()
                true
            }
            StaffResource.BENEFICIARIES -> {
                if (current.beneficiaries === captured.beneficiaries && current.beneficiaries != null) {
                    val reduced = current.withBeneficiaries(null)
                    session = reduced
                    runCatching { persistence.write(reduced) }.onFailure { persistence.clear() }
                }
                false
            }
        }
    }

    @Synchronized
    fun clear() {
        loaded = true
        session = null
        persistence.clear()
    }

    private fun StaffSession.grant(resource: StaffResource): AccessGrant? = when (resource) {
        StaffResource.SGT -> sgt
        StaffResource.BENEFICIARIES -> beneficiaries
    }
}
