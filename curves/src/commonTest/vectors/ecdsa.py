"""Writes the expected results for the tests of ECDSA on secp256k1 and P-256.

Run it from any folder: python3 ecdsa.py
It rewrites the three CSV files next to it. The same script always writes the same bytes.

It takes the curves from curve_points.py, and the nonces of RFC 6979 from Python's hmac module.
"""

import hashlib
import hmac
import random

from curve_points import CURVES, number, write


def nonces(curve, d, digest, extra_entropy):
    """The nonces of RFC 6979, section 3.2, with the additional data of section 3.6."""

    def mac(key, message):
        return hmac.new(key, message, hashlib.sha256).digest()

    seed = bytes.fromhex(number(d) + number(digest % curve.n) + extra_entropy)
    key, value = bytes(32), b"\x01" * 32
    for separator in (b"\x00", b"\x01"):
        key = mac(key, value + separator + seed)
        value = mac(key, value)
    while True:
        value = mac(key, value)
        yield int.from_bytes(value, "big")
        key = mac(key, value + b"\x00")
        value = mac(key, value)


def raw_signature(curve, d, digest, k):
    """r, s and the recovery id before s is made low, or None when k gives no signature."""
    if not 0 < k < curve.n:
        return None
    x, y = curve.times(k, curve.g)
    r = x % curve.n
    s = pow(k, -1, curve.n) * (digest + r * d) % curve.n
    return None if r == 0 or s == 0 else (r, s, (2 if x >= curve.n else 0) + y % 2)


def sign(curve, d, digest, ks):
    r, s, recovery_id = next(filter(None, (raw_signature(curve, d, digest, k) for k in ks)))
    if curve.name == "secp256k1" and s > curve.n // 2:
        s, recovery_id = curve.n - s, recovery_id ^ 1
    return r, s, recovery_id


def verifies(curve, key, digest, r, s):
    inverse = pow(s, -1, curve.n)
    point = curve.plus(curve.times(digest * inverse % curve.n, curve.g), curve.times(r * inverse % curve.n, key))
    return point is not None and point[0] % curve.n == r


def point_with_x(curve, x, is_odd):
    """The point with this x whose y is odd or not, or None when no point has this x."""
    if x >= curve.p:
        return None
    square = (x**3 + curve.a * x + curve.b) % curve.p
    y = pow(square, (curve.p + 1) // 4, curve.p)
    if y * y % curve.p != square:
        return None
    return (x, y) if y % 2 == is_odd else (x, curve.p - y)


def recover(curve, digest, r, s, recovery_id):
    point = point_with_x(curve, r + (curve.n if recovery_id >= 2 else 0), recovery_id % 2)
    if point is None:
        return None
    inverse = pow(r, -1, curve.n)
    key = curve.plus(curve.times(s * inverse % curve.n, point), curve.times(-digest * inverse % curve.n, curve.g))
    assert key is None or verifies(curve, key, digest, r, s)
    return key


def main():
    source = random.Random(10)

    # Deterministic signatures. A digest of n or more is a number that the nonce and s take mod n.
    rows = []
    for curve in CURVES:
        n = curve.n
        some = [source.randrange(1, n) for _ in range(2)]
        cases = [
            (d, digest, "")
            for d in [1, n - 1] + some
            for digest in [0, 1, n - 1, n, n + 1, 2**256 - 1, source.randrange(2**256)]
        ]
        for d in some:
            digest = source.randrange(2**256)
            for extra in [0, 1, n, 2**256 - 1, source.randrange(2**256)]:
                cases.append((d, digest, number(extra)))
        for d, digest, extra in cases:
            r, s, recovery_id = sign(curve, d, digest, nonces(curve, d, digest, extra))
            assert recover(curve, digest, r, s, recovery_id) == curve.times(d, curve.g)
            rows.append([curve.name, number(d), number(digest), extra, number(r), number(s), str(recovery_id)])
    write("ecdsa-signatures.csv", ["curve", "d", "digest", "extraEntropy", "r", "s", "recoveryId"], rows)

    # Signatures with nonces that the test gives. Only the last nonce of a row makes a signature.
    rows = []
    for curve in CURVES:
        n = curve.n
        d = source.randrange(1, n)
        cases, seen = [], set()
        # An even and an odd y of the point k*g, each with a low and a high s.
        while len(seen) < 4:
            digest, k = source.randrange(2**256), source.randrange(1, n)
            _, s, recovery_id = raw_signature(curve, d, digest, k)
            if (recovery_id, s > n // 2) not in seen:
                seen.add((recovery_id, s > n // 2))
                cases.append((digest, [k]))
        last = source.randrange(1, n)
        for refused in [0, n, n + 1, 2**256 - 1]:
            cases.append((source.randrange(2**256), [refused, last]))
        # The first nonce gives s = 0.
        zero = source.randrange(1, n)
        digest = -curve.times(zero, curve.g)[0] * d % n
        assert raw_signature(curve, d, digest, zero) is None
        cases += [(digest, [zero, last]), (digest, [n, zero, 0, last])]
        for digest, ks in cases:
            r, s, recovery_id = sign(curve, d, digest, ks)
            row = [number(d), number(digest), "".join(map(number, ks)), number(r), number(s), str(recovery_id)]
            rows.append([curve.name] + row)
    write("ecdsa-nonces.csv", ["curve", "d", "digest", "nonces", "r", "s", "recoveryId"], rows)

    # Public keys from signatures. None of these signatures has to come from a signer: r and s
    # with a point for r always have a key that fits, except where that key is the identity.
    rows = []
    for curve in CURVES:
        n, p = curve.n, curve.p
        cases = []
        for digest in [0, n - 1, n, 2**256 - 1, source.randrange(2**256)]:
            r, s, _ = sign(curve, source.randrange(1, n), digest, [source.randrange(1, n)])
            cases += [(digest, r, s, 0), (digest, r, s, 1), (digest, r, n - s, 0), (digest, r, n - s, 1)]
            # r + n is p or more.
            cases += [(digest, r, s, 2), (digest, r, s, 3)]
        digest, s = source.randrange(2**256), source.randrange(1, n)
        # The smallest and the largest r whose r + n is x of a point.
        smallest = next(r for r in range(1, p - n) if point_with_x(curve, r + n, 0))
        largest = next(r for r in range(p - n - 1, 0, -1) if point_with_x(curve, r + n, 0))
        cases += [(digest, r, s, recovery_id) for r in (smallest, largest) for recovery_id in (2, 3)]
        # r + n is p or more, and r + n - p is x of a point.
        wrapped = p - n + next(x for x in range(n) if point_with_x(curve, x, 0))
        cases += [(digest, wrapped, s, recovery_id) for recovery_id in (2, 3)]
        # No point has r as its x.
        no_point = next(r for r in range(1, n) if point_with_x(curve, r, 0) is None)
        cases += [(digest, no_point, s, recovery_id) for recovery_id in (0, 1)]
        # s*(k*g) = digest*g, so the key would be the identity. The other recovery id has a key.
        k = source.randrange(1, n)
        x, y = curve.times(k, curve.g)
        assert x < n
        identity = (digest, x, digest * pow(k, -1, n) % n)
        assert recover(curve, *identity, y % 2) is None and recover(curve, *identity, 1 - y % 2)
        cases += [identity + (0,), identity + (1,)]
        for digest, r, s, recovery_id in cases:
            key = recover(curve, digest, r, s, recovery_id)
            text = "none" if key is None else number(key[0]) + number(key[1])
            rows.append([curve.name, number(digest), number(r), number(s), str(recovery_id), text])
    write("ecdsa-recoveries.csv", ["curve", "digest", "r", "s", "recoveryId", "publicKey"], rows)


if __name__ == "__main__":
    main()
