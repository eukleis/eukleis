"""Writes the expected results for the tests of GHASH.

Run it from any folder: python3 ghash.py
It rewrites ghash.csv next to it. The same script always writes the same bytes.

The product follows algorithm 1 of NIST SP 800-38D, one bit at a time, with Python's integers.
"""

import csv
import pathlib
import random

R = 0xE1 << 120


def product(x, y):
    """Algorithm 1. The highest bit of a number is bit 0 of the block."""
    z = 0
    for place in range(127, -1, -1):
        if x >> place & 1:
            z ^= y
        y = y >> 1 ^ (R if y & 1 else 0)
    return z


def ghash(key, text):
    """Algorithm 2, after zeros up to the end of a block."""
    text += bytes(-len(text) % 16)
    y = 0
    for at in range(0, len(text), 16):
        y = product(y ^ int.from_bytes(text[at : at + 16], "big"), key)
    return y


def cases():
    source = random.Random("ghash")
    ones = (1 << 128) - 1
    # Each bit alone, in the key and in the text
    for place in range(128):
        yield 1 << place, source.randbytes(16)
        yield source.getrandbits(128), (1 << place).to_bytes(16, "big")
    # The largest sums in the products of words
    for count in range(1, 5):
        yield ones, b"\xff" * (16 * count)
    # The number 1 of the field is the highest bit.
    yield 1 << 127, source.randbytes(64)
    yield 0, source.randbytes(64)
    yield source.getrandbits(128), bytes(64)
    # Every length up to four blocks, the empty text too
    for size in range(65):
        yield source.getrandbits(128), source.randbytes(size)
    for count in (8, 33, 100):
        yield source.getrandbits(128), source.randbytes(16 * count)


# The example of the paper that defines GCM (McGrew and Viega, test case 2): key, text and result
assert ghash(
    0x66E94BD4EF8A2C3B884CFA59CA342B2E,
    bytes.fromhex("0388dace60b6a392f328c2b971b2fe7800000000000000000000000000000080"),
) == 0xF38CBB1AD69223DCC3457AE5B6B0F885

with open(pathlib.Path(__file__).with_name("ghash.csv"), "w", newline="") as file:
    writer = csv.writer(file, lineterminator="\n")
    writer.writerow(["key", "text", "result"])
    for key, text in cases():
        writer.writerow([f"{key:032x}", text.hex(), f"{ghash(key, text):032x}"])
