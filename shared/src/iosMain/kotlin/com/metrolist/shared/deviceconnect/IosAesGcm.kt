// Adapted from aattilio/Metrolist PR #5317 at 439c4f7f8b35f63f79c20b1e3b005881dc6a7346.
// Copyright (C) 2026 Alessio Attilio. Licensed under GPL-3.0.

package com.metrolist.shared.deviceconnect

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreCrypto.CCCrypt
import platform.CoreCrypto.kCCAlgorithmAES
import platform.CoreCrypto.kCCEncrypt
import platform.CoreCrypto.kCCOptionECBMode
import platform.CoreCrypto.kCCSuccess
import platform.posix.size_tVar

// CommonCrypto's CCCryptorGCM functions are private API that App Store Connect rejects (ITMS-90338),
// so AES-GCM is built from the public CCCrypt AES block cipher in AesGcmCore.
@OptIn(ExperimentalForeignApi::class)
internal object IosAesGcm {
    private const val GCM_IV_LEN = 12

    private val core = AesGcmCore(::aesEcb)

    fun encrypt(
        key: ByteArray,
        plaintext: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = encrypt(key, plaintext, associatedData, DeviceCrypto.secureRandomBytes(GCM_IV_LEN))

    internal fun encrypt(
        key: ByteArray,
        plaintext: ByteArray,
        associatedData: ByteArray,
        iv: ByteArray,
    ): ByteArray = core.encrypt(key, plaintext, associatedData, iv)

    fun decrypt(
        key: ByteArray,
        data: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = core.decrypt(key, data, associatedData)

    private fun aesEcb(
        key: ByteArray,
        blocks: ByteArray,
    ): ByteArray {
        val out = ByteArray(blocks.size)
        memScoped {
            val moved = alloc<size_tVar>()
            val status =
                key.usePinned { keyPinned ->
                    blocks.usePinned { inPinned ->
                        out.usePinned { outPinned ->
                            CCCrypt(
                                kCCEncrypt.convert(),
                                kCCAlgorithmAES.convert(),
                                kCCOptionECBMode.convert(),
                                keyPinned.addressOf(0),
                                key.size.convert(),
                                null,
                                inPinned.addressOf(0),
                                blocks.size.convert(),
                                outPinned.addressOf(0),
                                out.size.convert(),
                                moved.ptr,
                            )
                        }
                    }
                }
            check(status == kCCSuccess && moved.value.toInt() == blocks.size) { "AES block encrypt failed: $status" }
        }
        return out
    }
}
