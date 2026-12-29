"""Writes the expected results for the tests of the Schnorr signatures of BIP-340.

Run it from any folder: python3 schnorr.py
It rewrites the CSV file next to it. The same script always writes the same bytes.

It takes the curve from curve_points.py. The names are those of BIP-340.
"""

import hashlib
import random

from curve_points import CURVES, number, write

SECP256K1 = CURVES[0]


def tagged_hash(tag, data):
    digest = hashlib.sha256(tag.encode()).digest()
    return hashlib.sha256(digest + digest + data).digest()


def challenge(r, p, m):
    return int.from_bytes(tagged_hash("BIP0340/challenge", r + p + m), "big") % SECP256K1.n


def coordinate(point):
    return bytes.fromhex(number(point[0]))


def with_even_y(point):
    return point if point[1] % 2 == 0 else SECP256K1.negative(point)


def sign(d, m, a):
    """The public key, the signature, and whether y of the points d*g and k*g are odd."""
    curve = SECP256K1
    p = curve.times(d, curve.g)
    p_is_odd = p[1] % 2
    if p_is_odd:
        d = curve.n - d
    t = d ^ int.from_bytes(tagged_hash("BIP0340/aux", a), "big")
    rand = tagged_hash("BIP0340/nonce", bytes.fromhex(number(t)) + coordinate(p) + m)
    k = int.from_bytes(rand, "big") % curve.n
    r = curve.times(k, curve.g)
    r_is_odd = r[1] % 2
    if r_is_odd:
        k = curve.n - k
    e = challenge(coordinate(r), coordinate(p), m)
    signature = coordinate(r) + bytes.fromhex(number((k + e * d) % curve.n))
    assert verifies(p, m, signature)
    return coordinate(p), signature, (p_is_odd, r_is_odd)


def verifies(p, m, signature):
    curve = SECP256K1
    p = with_even_y(p)
    s = int.from_bytes(signature[32:], "big")
    e = challenge(signature[:32], coordinate(p), m)
    r = curve.plus(curve.times(s, curve.g), curve.negative(curve.times(e, p)))
    return r is not None and r[1] % 2 == 0 and coordinate(r) == signature[:32]


def main():
    source = random.Random(11)
    n = SECP256K1.n

    keys = [1, 2, n - 1, n - 2] + [source.randrange(1, n) for _ in range(4)]
    fixed = [bytes(32), b"\xff" * 32]
    # The hashes for the nonce and for the challenge have 128 bytes before the message. So the
    # padding of SHA-256 needs one more block from 56 bytes on, and a new block starts at 64.
    sizes = [0, 1, 31, 32, 33, 55, 56, 57, 63, 64, 65, 119, 120, 128, 1000]
    cases = [(d, source.randbytes(32), a) for d in keys for a in fixed + [source.randbytes(32)]]
    cases += [(source.choice(keys), source.randbytes(size), source.randbytes(32)) for size in sizes]

    rows, seen = [], set()
    for d, m, a in cases:
        public_key, signature, parities = sign(d, m, a)
        seen.add(parities)
        rows.append([number(d), a.hex(), m.hex(), public_key.hex(), signature.hex()])
    # Signing negates d and k independently of each other.
    assert len(seen) == 4
    write("schnorr-signatures.csv", ["d", "auxRand", "message", "publicKey", "signature"], rows)


if __name__ == "__main__":
    main()
