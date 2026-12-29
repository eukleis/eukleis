"""Writes the expected results for the tests of the points of secp256k1 and P-256.

Run it from any folder: python3 curve_points.py
It rewrites the three CSV files next to it. The same script always writes the same bytes.

It adds points with the textbook formulas for affine coordinates and Python's integers. Eukleis
uses other formulas, so an error in one of the two shows as a difference.
"""

import random
from pathlib import Path


class Curve:
    """y^2 = x^3 + a*x + b mod p, with the base point g of order n. The identity is None."""

    def __init__(self, name, p, a, b, n, g):
        self.name, self.p, self.a, self.b, self.n, self.g = name, p, a, b, n, g
        assert self.has(g)
        assert self.times(n - 1, g) == self.negative(g)

    def has(self, point):
        x, y = point
        return (y * y - (x * x * x + self.a * x + self.b)) % self.p == 0

    def negative(self, point):
        return None if point is None else (point[0], -point[1] % self.p)

    def plus(self, first, second):
        if first is None:
            return second
        if second is None:
            return first
        (x1, y1), (x2, y2) = first, second
        if x1 != x2:
            slope = (y2 - y1) * pow(x2 - x1, -1, self.p)
        elif y1 == y2:
            slope = (3 * x1 * x1 + self.a) * pow(2 * y1, -1, self.p)
        else:
            return None
        x = (slope * slope - x1 - x2) % self.p
        return x, (slope * (x1 - x) - y1) % self.p

    def times(self, k, point):
        result = None
        for bit in f"{k:b}":
            result = self.plus(result, result)
            if bit == "1":
                result = self.plus(result, point)
        return result


CURVES = [
    Curve(
        "secp256k1",
        p=2**256 - 2**32 - 977,
        a=0,
        b=7,
        n=0xFFFFFFFF_FFFFFFFF_FFFFFFFF_FFFFFFFE_BAAEDCE6_AF48A03B_BFD25E8C_D0364141,
        g=(
            0x79BE667E_F9DCBBAC_55A06295_CE870B07_029BFCDB_2DCE28D9_59F2815B_16F81798,
            0x483ADA77_26A3C465_5DA4FBFC_0E1108A8_FD17B448_A6855419_9C47D08F_FB10D4B8,
        ),
    ),
    Curve(
        "p256",
        p=2**256 - 2**224 + 2**192 + 2**96 - 1,
        a=-3,
        b=0x5AC635D8_AA3A93E7_B3EBBD55_769886BC_651D06B0_CC53B0F6_3BCE3C3E_27D2604B,
        n=0xFFFFFFFF_00000000_FFFFFFFF_FFFFFFFF_BCE6FAAD_A7179E84_F3B9CAC2_FC632551,
        g=(
            0x6B17D1F2_E12C4247_F8BCE6E5_63A440F2_77037D81_2DEB33A0_F4A13945_D898C296,
            0x4FE342E2_FE1A7F9B_8EE7EB4A_7C0F9E16_2BCE3357_6B315ECE_CBB64068_37BF51F5,
        ),
    ),
]


def number(value):
    return f"{value:064x}"


def text(point):
    """x and y after each other, or a word for the identity."""
    return "identity" if point is None else number(point[0]) + number(point[1])


def write(name, header, rows):
    lines = "\n".join([",".join(header)] + [",".join(row) for row in rows]) + "\n"
    (Path(__file__).parent / name).write_text(lines, newline="\n")


def with_the_same_y(curve, point):
    """Another point with the same y, when the curve is y^2 = x^3 + b."""
    cube_root = pow(2, (curve.p - 1) // 3, curve.p)
    other = (point[0] * cube_root % curve.p, point[1])
    assert other != point and curve.has(other)
    return other


def main():
    source = random.Random(8)

    # p + q. The cases with equal, opposite and missing points are where other formulas fail.
    rows = []
    for curve in CURVES:
        some = [curve.times(source.randrange(1, curve.n), curve.g) for _ in range(6)]
        pairs = [(None, None)]
        for point in [curve.g] + some[:3]:
            pairs += [(point, point), (point, curve.negative(point)), (point, None), (None, point)]
            pairs += [(point, curve.plus(point, point)), (curve.negative(point), curve.plus(point, point))]
        pairs += [(first, second) for first in some for second in some if first != second]
        if curve.a == 0:
            for point in some[:3]:
                other = with_the_same_y(curve, point)
                pairs += [(point, other), (point, curve.negative(other))]
        rows += [[curve.name, text(p), text(q), text(curve.plus(p, q))] for p, q in pairs]
    write("point-sums.csv", ["curve", "p", "q", "sum"], rows)

    # k*p. The multiplication splits k into signed digits of 4 bits, from -7 to 8. So a digit of 8
    # is the last one without a carry, and 9 the first one with a carry.
    rows = []
    for curve in CURVES:
        n = curve.n
        scalars = list(range(0, 18)) + [n - 1, n - 2, n - 8, n - 9, n - 16, (n - 1) // 2, (n + 1) // 2]
        scalars += [int(digit * 64, 16) for digit in "123456789abcde"] + [int("f" * 63, 16), int("89" * 32, 16)]
        scalars += [2**252, 8 * 2**252, 9 * 2**252, 2**255 - 1] + [source.randrange(n) for _ in range(10)]
        other = curve.times(source.randrange(1, n), curve.g)
        for k in scalars:
            assert k < n
            for point in (curve.g, other):
                rows.append([curve.name, number(k), text(point), text(curve.times(k, point))])
        rows.append([curve.name, number(source.randrange(n)), text(None), text(None)])
    write("point-multiples.csv", ["curve", "k", "p", "product"], rows)

    # a*g + b*p
    rows = []
    for curve in CURVES:
        n, g = curve.n, curve.g
        k = source.randrange(1, n)
        other = curve.times(k, g)
        a, b = source.randrange(1, n), source.randrange(1, n)
        cases = [(0, 0, other), (0, b, other), (a, 0, other), (1, 1, other), (n - 1, n - 1, other)]
        # The two products are equal, or opposite.
        cases += [(b * k % n, b, other), (-b * k % n, b, other), (1, 1, g), (1, n - 1, g), (n - 1, 1, g), (a, a, g)]
        cases += [(1, 1, curve.negative(g)), (a, b, None)]
        # Long runs of zeros and of ones in b.
        cases += [(a, b, other) for b in [2**255, 2**255 - 1, 2**128, n - 2**128, 15, 16, 17, 31, 32, 33]]
        cases += [(source.randrange(n), source.randrange(n), other) for _ in range(10)]
        for a, b, point in cases:
            total = curve.plus(curve.times(a, g), curve.times(b, point))
            rows.append([curve.name, number(a), number(b), text(point), text(total)])
    write("point-double-multiples.csv", ["curve", "a", "b", "p", "sum"], rows)


if __name__ == "__main__":
    main()
