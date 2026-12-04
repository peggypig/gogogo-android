package cn.peggypig.gogogo.data

import android.content.Context
import android.net.Uri
import cn.peggypig.gogogo.R
import android.system.Os
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Locale

private const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
private const val MODE_600 = 384 // 0600
private const val MODE_700 = 448 // 0700

enum class CertKind(val fileName: String, val titleRes: Int) {
    CLIENT_CERT("client.crt", R.string.cert_client_cert),
    CLIENT_KEY("client.key", R.string.cert_client_key),
    CA("ca.crt", R.string.cert_ca),
}

data class CertInfo(
    val cn: String?,
    val subject: String,
    val issuer: String,
    val sans: List<String>,
    val notBefore: Long,
    val notAfter: Long,
    val fingerprint: String,
    val isCa: Boolean,
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = now > notAfter || now < notBefore

    fun daysRemaining(now: Long = System.currentTimeMillis()): Long =
        ((notAfter - now) / 86_400_000L).coerceAtLeast(0)
}

data class KeyInfo(
    val fingerprint: String,
    val format: String,
)

data class CertSnapshot(
    val clientCert: CertInfo? = null,
    val clientCertError: String? = null,
    val clientKey: KeyInfo? = null,
    val clientKeyError: String? = null,
    val ca: CertInfo? = null,
    val caError: String? = null,
) {
    val ready: Boolean
        get() = clientCert?.let { !it.isCa && !it.isExpired() } == true &&
            clientCertError == null &&
            clientKey != null &&
            clientKeyError == null &&
            ca?.let { it.isCa && !it.isExpired() } == true &&
            caError == null

    val missing: List<CertKind>
        get() = buildList {
            if (clientCert == null && clientCertError == null) add(CertKind.CLIENT_CERT)
            if (clientKey == null && clientKeyError == null) add(CertKind.CLIENT_KEY)
            if (ca == null && caError == null) add(CertKind.CA)
        }
}

class CertRepository(private val context: Context) {
    fun fileFor(kind: CertKind): File = File(certDir(context), kind.fileName)

    fun ensureDir(): File {
        val dir = certDir(context)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        Os.chmod(dir.absolutePath, MODE_700)
        return dir
    }

    suspend fun snapshot(): CertSnapshot = withContext(Dispatchers.IO) {
        snapshotBlocking()
    }

    fun snapshotBlocking(): CertSnapshot {
        ensureDir()
        val clientCert = readCert(CertKind.CLIENT_CERT)
        val ca = readCert(CertKind.CA)
        val key = readKey()
        return CertSnapshot(
            clientCert = clientCert.value,
            clientCertError = clientCert.error,
            clientKey = key.value,
            clientKeyError = key.error,
            ca = ca.value,
            caError = ca.error,
        )
    }

    suspend fun import(uri: Uri, kind: CertKind): CertSnapshot = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.readBytes()
        } ?: throw IllegalArgumentException(context.getString(R.string.cert_error_unreadable))

        require(bytes.isNotEmpty()) { context.getString(R.string.cert_error_empty) }
        require(bytes.size <= MAX_IMPORT_BYTES) {
            context.getString(R.string.cert_error_too_large)
        }

        when (kind) {
            CertKind.CLIENT_CERT -> {
                val info = parseCertificate(bytes)
                require(!info.isCa) { context.getString(R.string.cert_error_is_ca) }
            }

            CertKind.CA -> {
                val info = parseCertificate(bytes)
                require(info.isCa) { context.getString(R.string.cert_error_not_ca) }
            }

            CertKind.CLIENT_KEY -> validatePrivateKey(bytes)
        }

        val dir = ensureDir()
        val temp = File.createTempFile("import-", ".tmp", dir)
        try {
            temp.writeBytes(bytes)
            Os.chmod(temp.absolutePath, MODE_600)
            val target = fileFor(kind)
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
            Os.chmod(target.absolutePath, MODE_600)
        } finally {
            if (temp.exists()) temp.delete()
        }

        snapshotBlocking()
    }

    suspend fun delete(kind: CertKind): CertSnapshot = withContext(Dispatchers.IO) {
        fileFor(kind).delete()
        snapshotBlocking()
    }

    private fun readCert(kind: CertKind): ParseResult<CertInfo> {
        val file = fileFor(kind)
        if (!file.isFile) return ParseResult(null, null)
        return runCatching {
            ParseResult(parseCertificate(file.readBytes()), null)
        }.getOrElse {
            ParseResult(null, it.message ?: context.getString(R.string.cert_error_unparsable))
        }
    }

    private fun readKey(): ParseResult<KeyInfo> {
        val file = fileFor(CertKind.CLIENT_KEY)
        if (!file.isFile) return ParseResult(null, null)
        return runCatching {
            val bytes = file.readBytes()
            validatePrivateKey(bytes)
            ParseResult(keyInfo(bytes), null)
        }.getOrElse {
            ParseResult(null, it.message ?: context.getString(R.string.cert_error_key_unparsable))
        }
    }

    private fun parseCertificate(bytes: ByteArray): CertInfo {
        val der = PemUtils.decodePem(bytes, "CERTIFICATE")
            ?: throw IllegalArgumentException(context.getString(R.string.cert_error_not_pem_cert))
        val certificate = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(der)) as X509Certificate

        val subject = certificate.subjectX500Principal.name
        val cn = Regex("(?:^|,)CN=([^,]+)").find(subject)?.groupValues?.get(1)
        val sans = certificate.subjectAlternativeNames
            ?.mapNotNull { entry ->
                val type = entry.getOrNull(0) as? Int ?: return@mapNotNull null
                val value = entry.getOrNull(1)?.toString() ?: return@mapNotNull null
                when (type) {
                    2 -> "DNS:$value"
                    7 -> "IP:$value"
                    else -> null
                }
            }
            .orEmpty()

        return CertInfo(
            cn = cn,
            subject = subject,
            issuer = certificate.issuerX500Principal.name,
            sans = sans,
            notBefore = certificate.notBefore.time,
            notAfter = certificate.notAfter.time,
            fingerprint = fingerprint(certificate.encoded),
            isCa = certificate.basicConstraints != -1,
        )
    }

    private fun validatePrivateKey(bytes: ByteArray) {
        val text = bytes.toString(Charsets.UTF_8)
        require(PemUtils.hasPrivateKey(text)) {
            context.getString(R.string.cert_error_not_pem_key)
        }
    }

    private fun keyInfo(bytes: ByteArray): KeyInfo {
        val text = bytes.toString(Charsets.UTF_8)
        val format = PemUtils.privateKeyLabel(text) ?: "PRIVATE KEY"
        return KeyInfo(fingerprint(bytes), format)
    }

    private fun fingerprint(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(":") { String.format(Locale.US, "%02X", it) }

    private data class ParseResult<T>(val value: T?, val error: String?)

    companion object {
        fun certDir(context: Context): File = File(context.filesDir, "certs")
    }
}

object PemUtils {
    fun decodePem(bytes: ByteArray, label: String): ByteArray? {
        val text = bytes.toString(Charsets.UTF_8)
        val begin = "-----BEGIN $label-----"
        val end = "-----END $label-----"
        val start = text.indexOf(begin)
        if (start < 0) return null
        val stop = text.indexOf(end, start + begin.length)
        if (stop < 0) return null
        val body = text.substring(start + begin.length, stop).replace(Regex("\\s"), "")
        if (body.isEmpty()) return null
        return runCatching { Base64.decode(body, Base64.DEFAULT) }.getOrNull()
    }

    fun hasPrivateKey(text: String): Boolean = privateKeyLabel(text) != null

    fun privateKeyLabel(text: String): String? = listOf(
        "PRIVATE KEY",
        "RSA PRIVATE KEY",
        "EC PRIVATE KEY",
    ).firstOrNull { text.contains("-----BEGIN $it-----") }
}
