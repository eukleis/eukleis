/*
 * ChaCha20 for 8 blocks at a time, and Poly1305 with products of 128 bits. Kotlin/Native has neither
 * the vectors nor such products. The names of the steps follow ChaCha20.kt and Poly1305.kt.
 *
 * No branch and no address depends on the key or on the bytes of a message.
 */
#include <stdint.h>
#include <string.h>

/* An ENTRY has a part of the stack of its own, which clear_stack overwrites afterwards. */
#define ENTRY static __attribute__((noinline))
#define HELPER static inline __attribute__((always_inline))

/* ChaCha20, section 2 of RFC 8439. The numbers have their lowest byte first, as on both processors. */

#define BLOCK_SIZE 64
/* The index of the word of the state that counts the blocks */
#define COUNTER 12
/* The number of blocks that are computed next to each other */
#define LANES 8

/*
 * The same word of 8 blocks. AVX2 has registers of this size. For SSE2 and NEON, the compiler takes
 * two registers of 16 bytes for each. Every x86-64 processor has SSE2, and every 64-bit ARM has NEON.
 */
typedef uint32_t Words __attribute__((vector_size(4 * LANES)));

#define ROTATE_LEFT(x, bits) (((x) << (bits)) | ((x) >> (32 - (bits))))

#define QUARTER_ROUND(a, b, c, d) \
    a += b; d = ROTATE_LEFT(d ^ a, 16); \
    c += d; b = ROTATE_LEFT(b ^ c, 12); \
    a += b; d = ROTATE_LEFT(d ^ a, 8); \
    c += d; b = ROTATE_LEFT(b ^ c, 7);

/* The 20 rounds, for an array of 16 numbers or of 16 vectors. First the four columns, then the four diagonals. */
#define PERMUTE(x) \
    for (int i = 0; i < 10; i++) { \
        QUARTER_ROUND(x[0], x[4], x[8], x[12]) \
        QUARTER_ROUND(x[1], x[5], x[9], x[13]) \
        QUARTER_ROUND(x[2], x[6], x[10], x[14]) \
        QUARTER_ROUND(x[3], x[7], x[11], x[15]) \
        QUARTER_ROUND(x[0], x[5], x[10], x[15]) \
        QUARTER_ROUND(x[1], x[6], x[11], x[12]) \
        QUARTER_ROUND(x[2], x[7], x[8], x[13]) \
        QUARTER_ROUND(x[3], x[4], x[9], x[14]) \
    }

/* Exchanges rows and columns of 8 rows. Each of the three passes interleaves the first four rows with the last four. */
HELPER void transpose(Words *x) {
    for (int pass = 0; pass < 3; pass++) {
        Words y[LANES];
        for (int i = 0; i < LANES / 2; i++) {
            y[2 * i] = __builtin_shufflevector(x[i], x[i + 4], 0, 8, 1, 9, 2, 10, 3, 11);
            y[2 * i + 1] = __builtin_shufflevector(x[i], x[i + 4], 4, 12, 5, 13, 6, 14, 7, 15);
        }
        memcpy(x, y, sizeof(y));
    }
}

/* XORs text with 8 blocks of the key stream, from the one of the state on. */
HELPER void xor_lanes(const uint32_t *state, uint8_t *text) {
    Words first[16], x[16];
    for (int i = 0; i < 16; i++) first[i] = state[i] - (Words){0};
    first[COUNTER] += (Words){0, 1, 2, 3, 4, 5, 6, 7};
    memcpy(x, first, sizeof(x));
    PERMUTE(x)
    for (int i = 0; i < 16; i++) x[i] += first[i];

    /* Row n of each half then has words of block n: 0 to 7 in the first half, and 8 to 15 in the second one. */
    transpose(x);
    transpose(x + LANES);
    for (int i = 0; i < 16; i++) {
        uint8_t *at = text + 32 * (2 * (i % LANES) + i / LANES);
        Words words;
        memcpy(&words, at, sizeof(words));
        words ^= x[i];
        memcpy(at, &words, sizeof(words));
    }
}

/* XORs the first size bytes of text with one block of the key stream. */
static void xor_block(const uint32_t *state, uint8_t *text, int64_t size) {
    uint32_t x[16];
    memcpy(x, state, sizeof(x));
    PERMUTE(x)
    for (int i = 0; i < 16; i++) x[i] += state[i];
    const uint8_t *stream = (const uint8_t *)x;
    for (int i = 0; i < size; i++) text[i] ^= stream[i];
}

/* XORs text with the key stream from block 1 on. Block 0 is for Poly1305. */
HELPER void add_key_stream(const uint32_t *first_state, uint8_t *text, int32_t size) {
    uint32_t state[16];
    memcpy(state, first_state, sizeof(state));
    state[COUNTER] = 1;
    int64_t at = 0;
    /* 8 blocks take about as long as 2 single ones with AVX2, and as 4 with SSE2. */
    for (; size - at > 3 * BLOCK_SIZE; at += LANES * BLOCK_SIZE) {
        /* The end of the text goes through last. A second call of xor_lanes for it would double the stack of a debug program. */
        uint8_t last[LANES * BLOCK_SIZE];
        int64_t last_size = size - at < LANES * BLOCK_SIZE ? size - at : 0;
        if (last_size) {
            memset(last, 0, sizeof(last));
            memcpy(last, text + at, last_size);
        }
        xor_lanes(state, last_size ? last : text + at);
        if (last_size) memcpy(text + at, last, last_size);
        state[COUNTER] += LANES;
    }
    for (; at < size; at += BLOCK_SIZE) {
        xor_block(state, text + at, size - at < BLOCK_SIZE ? size - at : BLOCK_SIZE);
        state[COUNTER]++;
    }
}

ENTRY void add_key_stream_baseline(const uint32_t *state, uint8_t *text, int32_t size) {
    add_key_stream(state, text, size);
}

#if defined(__x86_64__)
__attribute__((target("avx2"))) ENTRY void add_key_stream_avx2(const uint32_t *state, uint8_t *text, int32_t size) {
    add_key_stream(state, text, size);
}

/* In a debug program with SSE2, add_key_stream uses nearly 6 KiB of the stack. clear_stack overwrites only the first 4. */
ENTRY void clear_stack_of_sse2(void) {
    uint8_t bytes[6144];
    memset(bytes, 0, sizeof(bytes));
    __asm__ volatile("" : : "r"(bytes) : "memory");
}
#endif

HELPER void add_key_stream_with(const uint32_t *state, uint8_t *text, int32_t size, int32_t use_avx2) {
#if defined(__x86_64__)
    if (use_avx2) {
        add_key_stream_avx2(state, text, size);
        return;
    }
#endif
    add_key_stream_baseline(state, text, size);
#if defined(__x86_64__)
    clear_stack_of_sse2();
#endif
}

/*
 * Poly1305, section 2.5 of RFC 8439. A number mod p = 2^130 - 5 is l0 + l1 * 2^44 + l2 * 2^88. The
 * limbs have 44, 44 and 42 bits, and l1 can be a little larger, because reduce adds the last carry to it.
 */

typedef unsigned __int128 Wide;
typedef struct { uint64_t l0, l1, l2; } Number;
/* A sum of products, with limbs of the same weights. Every limb stays far below 2^128. */
typedef struct { Wide l0, l1, l2; } Product;

#define MASK_44 0xfffffffffff
#define MASK_42 0x3ffffffffff

/* The number of blocks for one reduction */
#define BATCH 4
/* From this number of bytes on, batches save more time than the powers of r cost. */
#define MIN_SIZE_FOR_BATCHES 256

HELPER uint64_t load(const uint8_t *from) {
    uint64_t word;
    memcpy(&word, from, 8);
    return word;
}

/* The number of 128 bits at from, and a bit of the weight 2^128 */
HELPER Number number_of(uint64_t low, uint64_t high, uint64_t bit_128) {
    return (Number){low & MASK_44, ((low >> 44) | (high << 20)) & MASK_44, (high >> 24) | (bit_128 << 40)};
}

HELPER void add_product(Product *sum, Number x, Number y) {
    /* A product with the weight 2^132 or more goes to a lower limb, times 20: 2^132 = 4 * 2^130, and 2^130 is 5 mod p. */
    uint64_t s1 = 20 * y.l1;
    uint64_t s2 = 20 * y.l2;
    sum->l0 += (Wide)x.l0 * y.l0 + (Wide)x.l1 * s2 + (Wide)x.l2 * s1;
    sum->l1 += (Wide)x.l0 * y.l1 + (Wide)x.l1 * y.l0 + (Wide)x.l2 * s2;
    sum->l2 += (Wide)x.l0 * y.l2 + (Wide)x.l1 * y.l1 + (Wide)x.l2 * y.l0;
}

HELPER Number reduce(Product sum) {
    sum.l1 += (uint64_t)(sum.l0 >> 44);
    sum.l2 += (uint64_t)(sum.l1 >> 44);
    uint64_t l0 = ((uint64_t)sum.l0 & MASK_44) + 5 * (uint64_t)(sum.l2 >> 42);
    return (Number){l0 & MASK_44, ((uint64_t)sum.l1 & MASK_44) + (l0 >> 44), (uint64_t)sum.l2 & MASK_42};
}

/* Adds count blocks to the text. powers has r, r^2 and so on. */
HELPER Number add_blocks(Number h, const Number *powers, const uint8_t *data, int count) {
    Product sum = {0, 0, 0};
    for (int i = 0; i < count; i++) {
        Number x = number_of(load(data + 16 * i), load(data + 16 * i + 8), 1);
        if (i == 0) x = (Number){x.l0 + h.l0, x.l1 + h.l1, x.l2 + h.l2};
        add_product(&sum, x, powers[count - 1 - i]);
    }
    return reduce(sum);
}

/* Adds size bytes of data to the text, and then zeros up to the end of a block. */
HELPER Number add_bytes(Number h, const Number *powers, const uint8_t *data, int32_t size) {
    int64_t at = 0;
    if (size >= MIN_SIZE_FOR_BATCHES) {
        for (; size - at >= 16 * BATCH; at += 16 * BATCH) h = add_blocks(h, powers, data + at, BATCH);
    }
    for (; size - at >= 16; at += 16) h = add_blocks(h, powers, data + at, 1);
    if (at < size) {
        uint8_t last[16] = {0};
        memcpy(last, data + at, size - at);
        h = add_blocks(h, powers, last, 1);
    }
    return h;
}

/* Writes the powers of r, the first half of the key, for texts whose parts have up to max_size bytes. */
HELPER void make_powers(const uint8_t *key, int32_t max_size, Number *powers) {
    powers[0] = number_of(load(key) & 0x0ffffffc0fffffff, load(key + 8) & 0x0ffffffc0ffffffc, 0);
    if (max_size < MIN_SIZE_FOR_BATCHES) return;
    for (int i = 1; i < BATCH; i++) {
        Product product = {0, 0, 0};
        add_product(&product, powers[i - 1], powers[0]);
        powers[i] = reduce(product);
    }
}

/* Writes the tag for the number that is left at the end of the text. */
HELPER void finish(Number h, const uint8_t *key, uint8_t *result) {
    /*
     * reduce leaves a number below 2^130 + 2^60. It is p or more when adding 5 gives 2^130 or more.
     * The number minus p is then the number plus 5, without the bit for 2^130.
     */
    uint64_t carry = (h.l0 + 5) >> 44;
    carry = (h.l1 + carry) >> 44;
    h.l0 += 5 * ((h.l2 + carry) >> 42);

    /* The lowest 128 bits, plus the second half of the key */
    Wide sum = (Wide)h.l0 + ((Wide)h.l1 << 44) + ((Wide)h.l2 << 88);
    sum += ((Wide)load(key + 24) << 64) | load(key + 16);
    memcpy(result, &sum, 16);
}

/* The tag of section 2.8 of RFC 8439, with block 0 of the key stream as the key of Poly1305 */
ENTRY void make_tag(
    const uint32_t *first_state,
    const uint8_t *associated_data, int32_t associated_data_size,
    const uint8_t *text, int32_t text_size,
    uint8_t *result
) {
    uint32_t state[16];
    memcpy(state, first_state, sizeof(state));
    state[COUNTER] = 0;
    uint8_t key[BLOCK_SIZE] = {0};
    xor_block(state, key, BLOCK_SIZE);

    Number powers[BATCH];
    make_powers(key, associated_data_size > text_size ? associated_data_size : text_size, powers);
    Number h = {0, 0, 0};
    h = add_bytes(h, powers, associated_data, associated_data_size);
    h = add_bytes(h, powers, text, text_size);
    uint64_t sizes[2] = {associated_data_size, text_size};
    h = add_bytes(h, powers, (const uint8_t *)sizes, sizeof(sizes));
    finish(h, key, result);
}

/*
 * Overwrites the part of the stack that the functions above have used. They leave the key, key
 * stream, text and powers of r there, also in copies that only the compiler makes. That part is
 * smaller than 4 KiB, in release and in debug programs, except for the one of clear_stack_of_sse2.
 * The empty assembly keeps the compiler from leaving the zeros out.
 *
 * The functions leave such secrets in registers too. With the attribute, this one sets every register
 * to zero that a function may change.
 */
__attribute__((zero_call_used_regs("all"))) ENTRY void clear_stack(void) {
    uint8_t bytes[4096];
    memset(bytes, 0, sizeof(bytes));
    __asm__ volatile("" : : "r"(bytes) : "memory");
}
