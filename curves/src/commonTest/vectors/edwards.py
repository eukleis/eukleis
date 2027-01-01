"""Writes the expected results for the tests of the scalars and points of edwards25519.

Run it from any folder: python3 edwards.py
It rewrites the six CSV files next to it. The same script always writes the same bytes.

It adds points with the addition law for affine coordinates and Python's integers. Eukleis uses
other formulas, so an error in one of the two shows as a difference.
"""

import hashlib
import random
from pathlib import Path

P = 2**255 - 19
D = -121665 * pow(121666, -1, P) % P
# The order of the base point
L = 2**252 + 27742317777372353535851937790883648493
IDENTITY = (0, 1)
ROOT_OF_MINUS_ONE = pow(2, (P - 1) // 4, P)


def has(point):
    """Whether the point is on the curve -x^2 + y^2 = 1 + d*x^2*y^2."""
    x, y = point
    return (-x * x + y * y - 1 - D * x * x * y * y) % P == 0


def negative(point):
    return -point[0] % P, point[1]


def plus(first, second):
    (x1, y1), (x2, y2) = first, second
    product = D * x1 * x2 * y1 * y2
    x = (x1 * y2 + x2 * y1) * pow(1 + product, -1, P)
    y = (y1 * y2 + x1 * x2) * pow(1 - product, -1, P)
    return x % P, y % P


def times(k, point):
    result = IDENTITY
    for bit in f"{k:b}":
        result = plus(result, result)
        if bit == "1":
            result = plus(result, point)
    return result


def x_of(y, is_odd):
    """The x of a point with this y, or None when the curve has no such point."""
    square = (y * y - 1) * pow(D * y * y + 1, -1, P) % P
    x = pow(square, (P + 3) // 8, P)
    if x * x % P != square:
        x = x * ROOT_OF_MINUS_ONE % P
    if x * x % P != square:
        return None
    return -x % P if x % 2 != is_odd else x


BASE_Y = 4 * pow(5, -1, P) % P
BASE = (x_of(BASE_Y, 0), BASE_Y)


def point_of_order_8():
    """L times a point of the whole curve has an order that divides 8."""
    y = 2
    while True:
        x = x_of(y, 0)
        if x is not None:
            point = times(L, (x, y))
            if times(4, point) != IDENTITY:
                return point
        y += 1


def number(value):
    return f"{value:064x}"


def text(point):
    """x and y after each other."""
    return number(point[0]) + number(point[1])


def encoded(y, sign):
    """The 32 bytes of RFC 8032 for a y below 2^255 and the bit for x."""
    return (y + (sign << 255)).to_bytes(32, "little").hex()


def sign_message(seed, message):
    """The public key and the signature, as RFC 8032 defines them."""
    digest = hashlib.sha512(seed).digest()
    scalar = int.from_bytes(digest[:32], "little") & (2**255 - 8) | 2**254
    x, y = times(scalar, BASE)
    public_key = bytes.fromhex(encoded(y, x % 2))
    nonce = int.from_bytes(hashlib.sha512(digest[32:] + message).digest(), "little") % L
    x, y = times(nonce, BASE)
    r = bytes.fromhex(encoded(y, x % 2))
    challenge = int.from_bytes(hashlib.sha512(r + public_key + message).digest(), "little")
    return public_key, r + ((nonce + challenge * scalar) % L).to_bytes(32, "little")


def write(name, header, rows):
    lines = "\n".join([",".join(header)] + [",".join(row) for row in rows]) + "\n"
    (Path(__file__).parent / name).write_text(lines, newline="\n")


def main():
    assert has(BASE) and times(L, BASE) == IDENTITY
    source = random.Random(8032)
    order_8 = point_of_order_8()
    # The eight points whose order divides 8. The first one is the identity.
    small = [times(k, order_8) for k in range(8)]
    assert len(set(small)) == 8 and times(8, order_8) == IDENTITY

    # p + q. Equal and opposite points, the identity and points of small order are where other
    # formulas fail.
    some = [times(source.randrange(1, L), BASE) for _ in range(5)]
    mixed = [plus(point, torsion) for point, torsion in zip(some, small[1:])]
    pairs = [(p, q) for p in small for q in small]
    for point in [BASE, some[0], mixed[0], mixed[1]]:
        pairs += [(point, point), (point, negative(point)), (point, IDENTITY), (IDENTITY, point)]
        pairs += [(point, plus(point, point)), (negative(point), plus(point, point))]
        pairs += [(point, torsion) for torsion in small[1:]]
    pairs += [(p, q) for p in some + mixed for q in some + mixed if p != q]
    write("edwards-sums.csv", ["p", "q", "sum"], [[text(p), text(q), text(plus(p, q))] for p, q in pairs])

    # k*B, for k below 2^255. The secret scalar of a key is above the order. The multiplication splits
    # k into signed digits of 4 bits, from -7 to 8. So a digit of 8 is the last one without a carry.
    scalars = list(range(0, 18)) + [L - 2, L - 1, L, L + 1, 2 * L, 7 * L, 2**254, 2**255 - 8, 2**255 - 1]
    scalars += [int("7" + digit * 63, 16) for digit in "0123456789abcdef"] + [int("78" * 32, 16)]
    scalars += [2**252, 2**252 - 1, 2**251] + [source.randrange(2**255) for _ in range(12)]
    write("edwards-multiples.csv", ["k", "product"], [[number(k), text(times(k, BASE))] for k in scalars])

    # a*B + b*p, for a and b below the order
    k = source.randrange(1, L)
    other = times(k, BASE)
    a, b = source.randrange(1, L), source.randrange(1, L)
    cases = [(0, 0, other), (0, b, other), (a, 0, other), (1, 1, other), (L - 1, L - 1, other)]
    # The two products are equal, or opposite.
    cases += [(b * k % L, b, other), (-b * k % L, b, other), (1, 1, BASE), (1, L - 1, BASE), (L - 1, 1, BASE)]
    cases += [(a, b, point) for point in small + mixed]
    # Long runs of zeros and of ones in b.
    cases += [(a, b, other) for b in [2**252, 2**252 - 1, 2**128, L - 2**128, 15, 16, 17, 31, 32, 33]]
    cases += [(source.randrange(L), source.randrange(L), other) for _ in range(10)]
    rows = [[number(a), number(b), text(p), text(plus(times(a, BASE), times(b, p)))] for a, b, p in cases]
    write("edwards-double-multiples.csv", ["a", "b", "p", "sum"], rows)

    # The points that 32 bytes stand for. A y of p or more, and a sign of 1 for x = 0, are encodings
    # that RFC 8032 refuses and ZIP 215 accepts.
    rows = []
    for y in list(range(0, 24)) + [P - 2, P - 1] + list(range(P, 2**255)) + [p[1] for p in small + some + mixed]:
        for sign in (0, 1):
            x = x_of(y % P, sign)
            if x is None:
                rows.append([encoded(y, sign), "none", ""])
                continue
            assert has((x, y % P))
            canonical = y < P and x % 2 == sign
            rows.append([encoded(y, sign), text((x, y % P)), "yes" if canonical else "no"])
    write("edwards-encodings.csv", ["bytes", "point", "canonical"], rows)

    # a*b + c mod the order, and the remainder of 64 bytes. A factor can have 256 bits, and c is below
    # the order.
    edges = [0, 1, 2, L - 2, L - 1]
    large = [L, L + 1, 2**255 - 8, 2**255 - 1, 2**256 - 1, 16 * L - 2**200]
    triples = [(a, b, c) for a in edges for b in edges for c in (0, 1, L - 1)]
    triples += [(a, b, L - 1) for a in large for b in large]
    triples += [(source.randrange(2**256), source.randrange(2**256), source.randrange(L)) for _ in range(40)]
    rows = [["product", number(a), number(b), number(c), number((a * b + c) % L)] for a, b, c in triples]
    wide = [0, 1, L - 1, L, L + 1, 2 * L - 1, 2 * L, 15 * L, 16 * L, 2**252, 2**256 - 1, 2**256, 2**512 - 1]
    wide += [L << shift for shift in (1, 3, 128, 255, 256, 259)] + [L * L, L * L - 1, 2**512 - 2**256, 2**260, 2**260 - 1]
    wide += [2**512 // L * L - 1, 2**512 // L * L] + [source.randrange(2**512) for _ in range(40)]
    rows += [["remainder", f"{n:0128x}", "", "", number(n % L)] for n in wide]
    write("edwards-scalars.csv", ["operation", "a", "b", "c", "result"], rows)

    # Signatures. The lengths are around the ends of the blocks of SHA-512, which hashes 32 bytes
    # before the message for the nonce, and 64 bytes for the challenge.
    rows = []
    for length in [0, 1, 32, 47, 48, 63, 64, 65, 79, 80, 95, 96, 97, 128, 175, 176, 191, 192, 300, 1000]:
        seed, message = source.randbytes(32), source.randbytes(length)
        public_key, signature = sign_message(seed, message)
        rows.append([seed.hex(), public_key.hex(), message.hex(), signature.hex()])
    write("edwards-signatures.csv", ["seed", "publicKey", "message", "signature"], rows)


if __name__ == "__main__":
    main()
