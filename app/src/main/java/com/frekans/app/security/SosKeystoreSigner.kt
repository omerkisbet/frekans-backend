package com.frekans.app.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Relqor SOS signing key V1.
 *
 * The private key remains in Android Keystore.
 * Public key registration and backend verification are separate steps.
 */
object SosKeystoreSigner {

    private const val KEY_ALIAS = "relqor_sos_signing_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"

    @Synchronized
    private fun getOrCreateEntry(): KeyStore.PrivateKeyEntry {

        val keyStore = KeyStore.getInstance(
            KEYSTORE_PROVIDER
        ).apply {
            load(null)
        }

        if (!keyStore.containsAlias(KEY_ALIAS)) {

            val generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC,
                KEYSTORE_PROVIDER
            )

            val specification = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN
            )
                .setAlgorithmParameterSpec(
                    ECGenParameterSpec("secp256r1")
                )
                .setDigests(
                    KeyProperties.DIGEST_SHA256
                )
                .setUserAuthenticationRequired(false)
                .build()

            generator.initialize(specification)
            generator.generateKeyPair()
        }

        return keyStore.getEntry(
            KEY_ALIAS,
            null
        ) as? KeyStore.PrivateKeyEntry
            ?: error("SOS signing key entry is invalid")
    }

    fun getPublicKeyBase64(): String {

        val publicKey = getOrCreateEntry()
            .certificate
            .publicKey

        return Base64.encodeToString(
            publicKey.encoded,
            Base64.NO_WRAP
        )
    }

    fun sign(payload: ByteArray): String {

        require(payload.isNotEmpty()) {
            "Signed payload cannot be empty"
        }

        val privateKey = getOrCreateEntry().privateKey

        val signature = Signature.getInstance(
            SIGNATURE_ALGORITHM
        )

        signature.initSign(privateKey)
        signature.update(payload)

        return Base64.encodeToString(
            signature.sign(),
            Base64.NO_WRAP
        )
    }
}