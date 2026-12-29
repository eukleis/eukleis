package dev.eukleis.curves.p256

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.spec.ECFieldFp
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec

/** P-256 as the JDK has it. The JDK no longer has secp256k1. */
internal val jdkP256: ECParameterSpec = AlgorithmParameters.getInstance("EC").run {
    init(ECGenParameterSpec("secp256r1"))
    getParameterSpec(ECParameterSpec::class.java)
}

internal val ECParameterSpec.p: BigInteger get() = (curve.field as ECFieldFp).p

internal val ECParameterSpec.n: BigInteger get() = order
