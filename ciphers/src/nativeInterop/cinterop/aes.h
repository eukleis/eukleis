/*
 * AES-256-GCM with the instructions of the processor, for x86-64 and 64-bit ARM. Kotlin has no
 * access to these instructions. The names of the steps follow Aes256.kt and Ghash.kt.
 *
 * No branch and no address depends on the key or on the bytes of a message.
 */
#include <stdint.h>
#include <string.h>

/* The numbers in the arrays have their lowest byte first, as on both processors. */
typedef uint8_t Block __attribute__((vector_size(16)));
typedef uint32_t Columns __attribute__((vector_size(16)));
typedef uint64_t Halves __attribute__((vector_size(16)));

/*
 * The part for each processor. aes_round is SubBytes, ShiftRows, MixColumns, and the XOR with the
 * round key. last_round leaves out MixColumns. multiply_low and multiply_high multiply the low and
 * the high halves of two blocks as polynomials.
 *
 * INSTRUCTIONS has noinline so that such a function has a part of the stack of its own, which
 * clear_stack overwrites afterwards.
 */
#if defined(__x86_64__)

#include <cpuid.h>
#include <immintrin.h>

#define INSTRUCTIONS __attribute__((noinline, target("aes,pclmul,ssse3")))
#define HELPER static inline __attribute__((always_inline, target("aes,pclmul,ssse3")))

static int32_t has_instructions(void) {
    unsigned int a, b, c, d;
    unsigned int needed = bit_AES | bit_PCLMUL | bit_SSSE3;
    return __get_cpuid(1, &a, &b, &c, &d) && (c & needed) == needed;
}

HELPER Block aes_round(Block x, Block key) { return (Block)_mm_aesenc_si128((__m128i)x, (__m128i)key); }
HELPER Block last_round(Block x, Block key) { return (Block)_mm_aesenclast_si128((__m128i)x, (__m128i)key); }
HELPER Block multiply_low(Block x, Block y) { return (Block)_mm_clmulepi64_si128((__m128i)x, (__m128i)y, 0x00); }
HELPER Block multiply_high(Block x, Block y) { return (Block)_mm_clmulepi64_si128((__m128i)x, (__m128i)y, 0x11); }

#elif defined(__aarch64__)

#include <arm_neon.h>
#if defined(__linux__)
#include <asm/hwcap.h>
#include <sys/auxv.h>
#endif

#define INSTRUCTIONS __attribute__((noinline, target("aes")))
#define HELPER static inline __attribute__((always_inline, target("aes")))

static int32_t has_instructions(void) {
#if defined(__linux__)
    unsigned long needed = HWCAP_AES | HWCAP_PMULL;
    return (getauxval(AT_HWCAP) & needed) == needed;
#else
    /* Every 64-bit processor of Apple has them. */
    return 1;
#endif
}

/* The instruction AESE adds its key before the other steps, so it gets zeros here. */
HELPER Block aes_round(Block x, Block key) { return (Block)vaesmcq_u8(vaeseq_u8((uint8x16_t)x, vdupq_n_u8(0))) ^ key; }
HELPER Block last_round(Block x, Block key) { return (Block)vaeseq_u8((uint8x16_t)x, vdupq_n_u8(0)) ^ key; }
HELPER Block multiply_low(Block x, Block y) { return (Block)vmull_p64((poly64_t)((Halves)x)[0], (poly64_t)((Halves)y)[0]); }
HELPER Block multiply_high(Block x, Block y) { return (Block)vmull_high_p64((poly64x2_t)x, (poly64x2_t)y); }

#endif

#define ROUNDS 14
/* The number of blocks that are computed next to each other. The processor starts an instruction before the last one ends. */
#define BATCH 8

HELPER Block load(const uint8_t *from) {
    Block block;
    memcpy(&block, from, 16);
    return block;
}

HELPER void store(uint8_t *to, Block block) { memcpy(to, &block, 16); }

HELPER Block reverse_bytes(Block x) {
    return __builtin_shufflevector(x, x, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0);
}

HELPER Block swap_halves(Block x) {
    return __builtin_shufflevector(x, x, 8, 9, 10, 11, 12, 13, 14, 15, 0, 1, 2, 3, 4, 5, 6, 7);
}

/* AES for the first count blocks of x */
HELPER void encrypt_blocks(const uint8_t *key, Block *x, int count) {
    for (int i = 0; i < count; i++) x[i] ^= load(key);
    for (int round = 1; round < ROUNDS; round++) {
        Block round_key = load(key + 16 * round);
        for (int i = 0; i < count; i++) x[i] = aes_round(x[i], round_key);
    }
    for (int i = 0; i < count; i++) x[i] = last_round(x[i], load(key + 16 * ROUNDS));
}

/* The S-box for each byte of a column. With four equal columns, ShiftRows changes nothing. */
HELPER uint32_t substitute(uint32_t column) {
    Columns columns = {column, column, column, column};
    return ((Columns)last_round((Block)columns, (Block){0}))[0];
}

/*
 * GHASH multiplies blocks whose first bit is the coefficient of x^0. With the bytes in the opposite
 * order, that is the lowest coefficient in the highest bit. RFC 8452 describes in appendix A how to
 * compute with such numbers: the key is doubled once, and each product is divided by x^128, both
 * modulo x^128 + x^127 + x^126 + x^121 + 1.
 */
#define POLYNOMIAL 0xc200000000000000

HELPER Block double_key(Block key) {
    uint64_t low = ((Halves)key)[0];
    uint64_t high = ((Halves)key)[1];
    uint64_t carry = 0 - (high >> 63);
    Halves result = {(low << 1) ^ (carry & 1), ((high << 1) | (low >> 63)) ^ (carry & POLYNOMIAL)};
    return (Block)result;
}

/* A sum of products before the division: of the low halves, of a low and a high half, and of the high halves. */
typedef struct { Block low, middle, high; } Product;

HELPER void add_product(Product *sum, Block x, Block y) {
    Block swapped = swap_halves(x);
    sum->low ^= multiply_low(x, y);
    sum->middle ^= multiply_low(swapped, y) ^ multiply_high(swapped, y);
    sum->high ^= multiply_high(x, y);
}

HELPER Block divide(Product sum) {
    Block zero = {0};
    Block polynomial = (Block)(Halves){POLYNOMIAL, 0};
    Block low = sum.low ^ __builtin_shufflevector(zero, sum.middle, 0, 1, 2, 3, 4, 5, 6, 7, 16, 17, 18, 19, 20, 21, 22, 23);
    Block high = sum.high ^ __builtin_shufflevector(sum.middle, zero, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23);
    low = swap_halves(low) ^ multiply_low(low, polynomial);
    low = swap_halves(low) ^ multiply_low(low, polynomial);
    return high ^ low;
}

HELPER Block multiply(Block x, Block y) {
    Product product = {{0}, {0}, {0}};
    add_product(&product, x, y);
    return divide(product);
}

/* Adds count blocks of data to the sum of GHASH. */
HELPER Block add_blocks(Block sum, const uint8_t *powers, const uint8_t *data, int count) {
    Product product = {{0}, {0}, {0}};
    for (int i = 0; i < count; i++) {
        Block x = reverse_bytes(load(data + 16 * i));
        if (i == 0) x ^= sum;
        add_product(&product, x, load(powers + 16 * (count - 1 - i)));
    }
    return divide(product);
}

/* Adds size bytes of data to the sum of GHASH, and then zeros up to the end of a block. */
HELPER Block add_bytes(Block sum, const uint8_t *powers, const uint8_t *data, int32_t size) {
    int64_t at = 0;
    for (; size - at >= 16 * BATCH; at += 16 * BATCH) sum = add_blocks(sum, powers, data + at, BATCH);
    for (; size - at >= 16; at += 16) sum = add_blocks(sum, powers, data + at, 1);
    if (at < size) {
        uint8_t last[16] = {0};
        memcpy(last, data + at, size - at);
        sum = add_blocks(sum, powers, last, 1);
    }
    return sum;
}

/* Adds the last block to the sum of GHASH, which has both sizes in bits. */
HELPER Block add_sizes(Block sum, const uint8_t *powers, int32_t associated_data_size, int32_t text_size) {
    Halves sizes = {8 * (uint64_t)text_size, 8 * (uint64_t)associated_data_size};
    return multiply(sum ^ (Block)sizes, load(powers));
}

/*
 * The first block of the key stream of a message, with the bytes in the opposite order. So the number
 * of the block is the first column. A nonce of 12 bytes stands in the block as it is. For another
 * size, the block is the hash of the nonce and its size.
 */
HELPER Columns first_counter(const uint8_t *key, const uint8_t *nonce, int32_t nonce_size) {
    if (nonce_size != 12) {
        const uint8_t *powers = key + 16 * (ROUNDS + 1);
        Block sum = {0};
        sum = add_bytes(sum, powers, nonce, nonce_size);
        return (Columns)add_sizes(sum, powers, 0, nonce_size);
    }
    uint8_t block[16] = {0};
    memcpy(block, nonce, 12);
    block[15] = 1;
    return (Columns)reverse_bytes(load(block));
}

/* Writes the round keys, and then the powers 1 to BATCH of the key of GHASH. */
static INSTRUCTIONS void make_key(const uint8_t *key, uint8_t *result) {
    /* KEYEXPANSION of FIPS 197 */
    memcpy(result, key, 32);
    for (int i = 8; i < 4 * (ROUNDS + 1); i++) {
        uint32_t column, before;
        memcpy(&column, result + 4 * (i - 1), 4);
        memcpy(&before, result + 4 * (i - 8), 4);
        if (i % 4 == 0) column = substitute(column);
        /* The round constant is a power of 2 up to 2^6 here. */
        if (i % 8 == 0) column = ((column >> 8) | (column << 24)) ^ (1u << (i / 8 - 1));
        column ^= before;
        memcpy(result + 4 * i, &column, 4);
    }

    Block hash_key = {0};
    encrypt_blocks(result, &hash_key, 1);
    hash_key = double_key(reverse_bytes(hash_key));
    Block power = hash_key;
    for (int i = 0; i < BATCH; i++) {
        store(result + 16 * (ROUNDS + 1 + i), power);
        power = multiply(power, hash_key);
    }
}

static INSTRUCTIONS void add_key_stream(
    const uint8_t *key, const uint8_t *nonce, int32_t nonce_size, uint8_t *text, int32_t size
) {
    /* The first block of the key stream encrypts the tag. */
    Columns counter = first_counter(key, nonce, nonce_size);
    for (int64_t at = 0; at < size; at += 16 * BATCH) {
        Block x[BATCH];
        for (int i = 0; i < BATCH; i++) {
            counter += (Columns){1, 0, 0, 0};
            x[i] = reverse_bytes((Block)counter);
        }
        encrypt_blocks(key, x, BATCH);
        if (size - at >= 16 * BATCH) {
            for (int i = 0; i < BATCH; i++) store(text + at + 16 * i, load(text + at + 16 * i) ^ x[i]);
        } else {
            uint8_t last[16 * BATCH] = {0};
            memcpy(last, text + at, size - at);
            for (int i = 0; i < BATCH; i++) store(last + 16 * i, load(last + 16 * i) ^ x[i]);
            memcpy(text + at, last, size - at);
        }
    }
}

static INSTRUCTIONS void make_tag(
    const uint8_t *key, const uint8_t *nonce, int32_t nonce_size,
    const uint8_t *associated_data, int32_t associated_data_size,
    const uint8_t *text, int32_t text_size,
    uint8_t *result
) {
    const uint8_t *powers = key + 16 * (ROUNDS + 1);
    Block sum = {0};
    sum = add_bytes(sum, powers, associated_data, associated_data_size);
    sum = add_bytes(sum, powers, text, text_size);
    sum = add_sizes(sum, powers, associated_data_size, text_size);

    Block mask = reverse_bytes((Block)first_counter(key, nonce, nonce_size));
    encrypt_blocks(key, &mask, 1);
    store(result, reverse_bytes(sum) ^ mask);
}

/*
 * Overwrites the part of the stack that the functions above have used, which is less than 2 KiB. The
 * most on Linux is 1456 bytes, for add_key_stream and make_tag in a debug program on arm64. They leave
 * key stream, text and powers of the key of GHASH there, also in copies that only the compiler makes.
 * The empty assembly keeps the compiler from leaving the zeros out.
 *
 * The functions leave such secrets in registers too. With the attribute, this one sets every register
 * to zero that a function may change.
 */
static __attribute__((noinline, zero_call_used_regs("all"))) void clear_stack(void) {
    uint8_t bytes[2048];
    memset(bytes, 0, sizeof(bytes));
    __asm__ volatile("" : : "r"(bytes) : "memory");
}
