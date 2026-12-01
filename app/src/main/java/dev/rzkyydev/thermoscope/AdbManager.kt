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
import java.math.BigInteger
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder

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
        val from = Date()
        val to = Date(from.time + 3650L * 86_400_000L)
        val name = X500Name("CN=ThermoScope")
        val serial = BigInteger.valueOf(Random().nextLong() and Long.MAX_VALUE)
        val signer = JcaContentSignerBuilder("SHA512withRSA").build(kp.private)
        val holder = JcaX509v3CertificateBuilder(name, serial, from, to, name, kp.public).build(signer)
        return kp.private to JcaX509CertificateConverter().getCertificate(holder)
    }

    companion object {
        @Volatile private var inst: AdbManager? = null
        fun get(c: Context): AdbManager =
            inst ?: synchronized(this) { inst ?: AdbManager(c.applicationContext).also { inst = it } }
    }
}
