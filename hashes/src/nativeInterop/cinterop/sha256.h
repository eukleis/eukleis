/*
 * SHA-256 with the instructions of the processor, for x86-64 and 64-bit ARM. Kotlin has no access to
 * these instructions. The names of the steps follow BlockwiseSha256.kt.
 *
 * No branch and no address depends on the bytes of a message.
 */
#include <stdint.h>
#include <string.h>

#define BLOCK_SIZE 64

/* K of section 4.2.2 of FIPS 180-4 */
static const uint32_t ROUND_CONSTANTS[64] __attribute__((aligned(16))) = {
    0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
    0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
    0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
    0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2,
};

/* Four words of the state or of a block. The first one is in the lowest bytes. */
typedef uint32_t Words __attribute__((vector_size(16)));

/*
 * The part for each processor. The state is in two vectors, in the order that the instructions want.
 * rounds computes four rounds, for which sums has the sums of a word and its constant. next_words
 * derives the next four words of the schedule from the last 16, which are in a to d.
 *
 * INSTRUCTIONS has noinline so that such a function has a part of the stack of its own, which
 * clear_stack overwrites afterwards.
 */
typedef struct { Words first, second; } State;

#if defined(__x86_64__)

#include <cpuid.h>
#include <immintrin.h>

#define INSTRUCTIONS static __attribute__((noinline, target("sha,sse4.1,ssse3")))
#define HELPER static inline __attribute__((always_inline, target("sha,sse4.1,ssse3")))

static int32_t has_instructions(void) {
    unsigned int a, b, c, d;
    unsigned int needed = bit_SSSE3 | bit_SSE4_1;
    if (!__get_cpuid(1, &a, &b, &c, &d) || (c & needed) != needed) return 0;
    return __get_cpuid_count(7, 0, &a, &b, &c, &d) && (b & bit_SHA) != 0;
}

/* The words a to h of FIPS 180-4, as f, e, b, a and h, g, d, c */
HELPER State load_state(const uint32_t *words) {
    Words abcd, efgh;
    memcpy(&abcd, words, 16);
    memcpy(&efgh, words + 4, 16);
    State state = {
        __builtin_shufflevector(efgh, abcd, 1, 0, 5, 4),
        __builtin_shufflevector(efgh, abcd, 3, 2, 7, 6),
    };
    return state;
}

HELPER void store_state(State state, uint32_t *words) {
    Words abcd = __builtin_shufflevector(state.first, state.second, 3, 2, 7, 6);
    Words efgh = __builtin_shufflevector(state.first, state.second, 1, 0, 5, 4);
    memcpy(words, &abcd, 16);
    memcpy(words + 4, &efgh, 16);
}

HELPER State rounds(State state, Words sums) {
    __m128i first = (__m128i)state.first, second = (__m128i)state.second;
    /* Each instruction computes two rounds, with the two lowest sums. */
    second = _mm_sha256rnds2_epu32(second, first, (__m128i)sums);
    first = _mm_sha256rnds2_epu32(first, second, _mm_shuffle_epi32((__m128i)sums, 0x0e));
    state.first = (Words)first;
    state.second = (Words)second;
    return state;
}

HELPER Words next_words(Words a, Words b, Words c, Words d) {
    Words sums = (Words)_mm_sha256msg1_epu32((__m128i)a, (__m128i)b) + __builtin_shufflevector(c, d, 1, 2, 3, 4);
    return (Words)_mm_sha256msg2_epu32((__m128i)sums, (__m128i)d);
}

#elif defined(__aarch64__)

#include <arm_neon.h>
#if defined(__linux__)
#include <asm/hwcap.h>
#include <sys/auxv.h>
#endif

#define INSTRUCTIONS static __attribute__((noinline, target("sha2")))
#define HELPER static inline __attribute__((always_inline, target("sha2")))

static int32_t has_instructions(void) {
#if defined(__linux__)
    return (getauxval(AT_HWCAP) & HWCAP_SHA2) != 0;
#else
    /* Every 64-bit processor of Apple has them. */
    return 1;
#endif
}

/* The words a to h of FIPS 180-4, as a, b, c, d and e, f, g, h */
HELPER State load_state(const uint32_t *words) {
    State state;
    memcpy(&state, words, 32);
    return state;
}

HELPER void store_state(State state, uint32_t *words) { memcpy(words, &state, 32); }

HELPER State rounds(State state, Words sums) {
    uint32x4_t first = (uint32x4_t)state.first, second = (uint32x4_t)state.second;
    state.first = (Words)vsha256hq_u32(first, second, (uint32x4_t)sums);
    state.second = (Words)vsha256h2q_u32(second, first, (uint32x4_t)sums);
    return state;
}

HELPER Words next_words(Words a, Words b, Words c, Words d) {
    uint32x4_t sums = vsha256su0q_u32((uint32x4_t)a, (uint32x4_t)b);
    return (Words)vsha256su1q_u32(sums, (uint32x4_t)c, (uint32x4_t)d);
}

#endif

/* Four words of the message, which has the highest byte of each word first */
HELPER Words load_words(const uint8_t *from) {
    uint8_t bytes __attribute__((vector_size(16)));
    memcpy(&bytes, from, 16);
    return (Words)__builtin_shufflevector(bytes, bytes, 3, 2, 1, 0, 7, 6, 5, 4, 11, 10, 9, 8, 15, 14, 13, 12);
}

/* Adds blocks of data to the 8 words of the state. */
INSTRUCTIONS void compress(uint32_t *words, const uint8_t *data, int32_t blocks) {
    State state = load_state(words);
    for (; blocks > 0; blocks--, data += BLOCK_SIZE) {
        State before = state;
        /* The last 16 words of the schedule. No round needs more. */
        Words schedule[4];
        for (int i = 0; i < 4; i++) schedule[i] = load_words(data + 16 * i);
#pragma clang loop unroll(full)
        for (int i = 0; i < 16; i++) {
            if (i >= 4) {
                schedule[i % 4] = next_words(schedule[i % 4], schedule[(i + 1) % 4], schedule[(i + 2) % 4], schedule[(i + 3) % 4]);
            }
            Words constants;
            memcpy(&constants, ROUND_CONSTANTS + 4 * i, 16);
            state = rounds(state, schedule[i % 4] + constants);
        }
        state.first += before.first;
        state.second += before.second;
    }
    store_state(state, words);
}

/* Writes the digest of data, 32 bytes, to result. */
static __attribute__((noinline)) void digest(const uint8_t *data, int32_t size, uint8_t *result) {
    /* H(0) of section 5.3.3 of FIPS 180-4 */
    uint32_t words[8] = {
        0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19,
    };
    int32_t rest = size % BLOCK_SIZE;
    if (size >= BLOCK_SIZE) compress(words, data, size / BLOCK_SIZE);

    /* The padding: a byte 0x80, zeros, and the length of the message in bits as the last 8 bytes of a block. */
    uint8_t last[2 * BLOCK_SIZE] = {0};
    int32_t last_size = rest < BLOCK_SIZE - 8 ? BLOCK_SIZE : 2 * BLOCK_SIZE;
    if (rest > 0) memcpy(last, data + size - rest, rest);
    last[rest] = 0x80;
    uint64_t bits = __builtin_bswap64((uint64_t)size * 8);
    memcpy(last + last_size - 8, &bits, 8);
    compress(words, last, last_size / BLOCK_SIZE);

    for (int i = 0; i < 8; i++) words[i] = __builtin_bswap32(words[i]);
    memcpy(result, words, 32);
}

/*
 * Overwrites the part of the stack that the functions above have used. They leave the message and
 * the state there, also in copies that only the compiler makes. The empty assembly keeps the compiler
 * from leaving the zeros out.
 *
 * The functions leave them in registers too. With the attribute, this one sets every register to zero
 * that a function may change.
 */
static __attribute__((noinline, zero_call_used_regs("all"))) void clear_stack(void) {
    uint8_t bytes[1024];
    memset(bytes, 0, sizeof(bytes));
    __asm__ volatile("" : : "r"(bytes) : "memory");
}
