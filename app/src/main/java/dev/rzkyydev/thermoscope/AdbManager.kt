package dev.rzkyydev.thermoscope

import android.content.Context
import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.Random
import sun.security.x509.*

/** Talks to this phone's own adbd via Wireless debugging (pair once, then connect). */
class AdbManager private constructor(ctx: Context) : AbsAdbConnectionManager() {
    private val key: PrivateKey
    private val cert: Certificate

    init {
        setApi(Build.VERSION.SDK_INT)
        val kf = File(ctx.filesDir, "adb_key")
        val cf = File(ctx.filesDir, "adb_cert")
        if (kf.exists() && cf.exists()) {
            key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(kf.readBytes()))
            cert = cf.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
        } else {
            val (k, c) = generate()
            key = k; cert = c
            kf.writeBytes(k.encoded); cf.writeBytes(c.encoded)
        }
    }

    override fun getPrivateKey(): PrivateKey = key
    override fun getCertificate(): Certificate = cert
    override fun getDeviceName(): String = "ThermoScope"

    fun shell(cmd: String): String =
        openStream("shell:$cmd").use { it.openInputStream().bufferedReader().readText() }

    private fun generate(): Pair<PrivateKey, Certificate> {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048, SecureRandom()) }.generateKeyPair()
        val alg = "SHA512withRSA"
        val from = Date()
        val to = Date(from.time + 3650L * 86_400_000L)
        val name = X500Name("CN=ThermoScope")
        val ext = CertificateExtensions().apply {
            set("SubjectKeyIdentifier", SubjectKeyIdentifierExtension(KeyIdentifier(kp.public).identifier))
            set("PrivateKeyUsage", PrivateKeyUsageExtension(from, to))
        }
        val info = X509CertInfo().apply {
            set("version", CertificateVersion(2))
            set("serialNumber", CertificateSerialNumber(Random().nextInt() and Int.MAX_VALUE))
            set("algorithmID", CertificateAlgorithmId(AlgorithmId.get(alg)))
            set("subject", CertificateSubjectName(name))
            set("key", CertificateX509Key(kp.public))
            set("validity", CertificateValidity(from, to))
            set("issuer", CertificateIssuerName(name))
            set("extensions", ext)
        }
        val c = X509CertImpl(info).apply { sign(kp.private, alg) }
        return kp.private to c
    }

    companion object {
        @Volatile private var inst: AdbManager? = null
        fun get(c: Context): AdbManager =
            inst ?: synchronized(this) { inst ?: AdbManager(c.applicationContext).also { inst = it } }
    }
}
