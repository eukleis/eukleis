"""Writes the expected results for the tests of ModularInteger, with Python's integers.

Run it from any folder: python3 modular_arithmetic.py
It rewrites the three CSV files next to it. The same script always writes the same bytes.
"""

import random
from pathlib import Path

MODULI = {
    "secp256k1 p": 2**256 - 2**32 - 977,
    "secp256k1 n": 0xFFFFFFFF_FFFFFFFF_FFFFFFFF_FFFFFFFE_BAAEDCE6_AF48A03B_BFD25E8C_D0364141,
    "p256 p": 2**256 - 2**224 + 2**192 + 2**96 - 1,
    "p256 n": 0xFFFFFFFF_00000000_FFFFFFFF_FFFFFFFF_BCE6FAAD_A7179E84_F3B9CAC2_FC632551,
    "curve25519 p": 2**255 - 19,
}

# A ModularInteger has ten limbs of 26 bits, the lowest first, and holds x as x * scale mod m.
LIMB_BITS = 26
R = 2**260
SCALES = {"secp256k1 p": 1, "secp256k1 n": R, "p256 p": R, "p256 n": R, "curve25519 p": 1}
LARGEST_LIMBS = [2**26 + 15] * 9 + [5 * 2**20 - 1]


def number(value):
    return f"{value:064x}"


def limbs_of(value):
    """The limbs of value. The last one takes every bit from 234 on."""
    return [(value >> (LIMB_BITS * i)) & (2**26 - 1) for i in range(9)] + [value >> (LIMB_BITS * 9)]


def value_of(limbs):
    return sum(limb << (LIMB_BITS * i) for i, limb in enumerate(limbs))


def square_root(a, m):
    """A square root of a when m % 4 is 3 and a has one, or else None."""
    if m % 4 != 3:
        return None
    root = pow(a, (m + 1) // 4, m)
    return root if root * root % m == a else None


def write(name, header, rows):
    text = "\n".join([",".join(header)] + [",".join(row) for row in rows]) + "\n"
    (Path(__file__).parent / name).write_text(text, newline="\n")


def results(a, b, m):
    return [number((a + b) % m), number((a - b) % m), number(a * b % m)]


def around_double(m):
    """The numbers around 2m, when 2m is below 2^256."""
    return [2 * m - 1, 2 * m, 2 * m + 1] if 2 * m < 2**256 else []


def main():
    # One source for each modulus. So a new modulus adds rows and changes no others.
    sources = {name: random.Random(name) for name in MODULI}

    # One number each: what 32 bytes hold, and the results of the operations with one operand.
    # Numbers from m on have only the column "reduced".
    rows = []
    for name, m in MODULI.items():
        below = [0, 1, 2, 3, 4, m - 1, m - 2, (m - 1) // 2, (m + 1) // 2, 2**256 - m, R % m, R * R % m]
        below += [2**26 - 1, 2**26, 2**52 - 1, 2**234 - 1, 2**234, 2**255 - 1, 2**255]
        below += [sources[name].randrange(m) for _ in range(12)]
        for x in [x % m for x in below]:
            root = square_root(x, m)
            row = [name, number(x), number(x), number(-x % m), number(x * x % m)]
            row += [number(pow(x, m - 2, m)), "none" if root is None else number(root)]
            rows.append(row)
        for x in [m, m + 1, m + 2] + around_double(m) + [2**256 - 2, 2**256 - 1]:
            rows.append([name, number(x), number(x % m), "", "", "", ""])
    write("modular-numbers.csv", ["modulus", "number", "reduced", "negation", "square", "inverse", "root"], rows)

    # Two numbers below m each.
    rows = []
    for name, m in MODULI.items():
        edges = [x % m for x in [0, 1, 2, m - 1, m - 2, (m + 1) // 2, 2**256 - m, 2**234 - 1, 2**255]]
        pairs = [(a, b) for a in edges for b in edges]
        pairs += [(sources[name].randrange(m), sources[name].randrange(m)) for _ in range(20)]
        rows += [[name, number(a), number(b)] + results(a, b, m) for a, b in pairs]
    write("modular-pairs.csv", ["modulus", "a", "b", "sum", "difference", "product"], rows)

    # Two numbers each, given by their limbs: the largest limbs that a ModularInteger can have,
    # and numbers from m on, which only an unreduced result has.
    rows = []
    for name, m in MODULI.items():
        limbs = [
            [0] * 10,
            LARGEST_LIMBS,
            [limb if i % 2 == 0 else 0 for i, limb in enumerate(LARGEST_LIMBS)],
            [limb if i % 2 == 1 else 0 for i, limb in enumerate(LARGEST_LIMBS)],
            [0] * 9 + LARGEST_LIMBS[9:],
            LARGEST_LIMBS[:9] + [0],
        ]
        numbers = [1, m - 1, m, m + 1] + around_double(m) + [2**256 - 1, 2**256, 2**256 + 1]
        limbs += [limbs_of(x) for x in numbers]
        unscale = pow(SCALES[name], -1, m)
        for a in limbs:
            for b in limbs:
                x, y = value_of(a) * unscale % m, value_of(b) * unscale % m
                texts = ["".join(f"{limb:08x}" for limb in value) for value in (a, b)]
                rows.append([name] + texts + [number(x)] + results(x, y, m))
    write("modular-limbs.csv", ["modulus", "aLimbs", "bLimbs", "a", "sum", "difference", "product"], rows)


if __name__ == "__main__":
    main()
