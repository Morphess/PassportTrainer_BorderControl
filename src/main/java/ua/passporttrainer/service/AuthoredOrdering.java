package ua.passporttrainer.service;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fixed UTF-8 FNV-1a identity hash plus SplitMix64 finalization; no JVM/object hashes. */
final class AuthoredOrdering {
    static final long QUESTIONS = 0x415554485F515354L;
    static final long OPTIONS = 0x415554485F4F5054L;

    private AuthoredOrdering() { }

    static long seed(long root, long namespace, String identity) {
        return mix(root ^ namespace ^ identityHash(identity));
    }

    static long identityHash(String identity) {
        long hash = 0xcbf29ce484222325L;
        for (byte value : identity.getBytes(StandardCharsets.UTF_8)) {
            hash = (hash ^ (value & 0xffL)) * 0x100000001b3L;
        }
        return hash;
    }

    static long mix(long mixed) {
        mixed = (mixed ^ (mixed >>> 30)) * 0xbf58476d1ce4e5b9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94d049bb133111ebL;
        return mixed ^ (mixed >>> 31);
    }

    static <T> void shuffle(List<T> values, long seed) {
        SplittableRandom random = new SplittableRandom(seed);
        for (int index = values.size() - 1; index > 0; index--) {
            Collections.swap(values, index, random.nextInt(index + 1));
        }
    }
}
