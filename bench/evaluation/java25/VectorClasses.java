package org.dynamisengine.burr;

import jdk.incubator.vector.IntVector;
import jdk.incubator.vector.VectorSpecies;

import static jdk.incubator.vector.VectorOperators.GT;
import static jdk.incubator.vector.VectorOperators.ULE;
import static org.dynamisengine.burr.Llama3CharacterClasses.*;

/** Only loaded by the explicit vector trial. All offsets count Unicode code points. */
final class VectorClasses {
    private static final VectorSpecies<Integer> SPECIES = IntVector.SPECIES_PREFERRED;

    private VectorClasses() {}

    static int lanes() {
        return SPECIES.length();
    }

    static int classify(int[] points, int[] kinds, int count) {
        int limit = SPECIES.loopBound(count);
        int accelerated = 0;
        int lanes = SPECIES.length();
        for (int i = 0; i < limit; i += lanes) {
            IntVector cp = IntVector.fromArray(SPECIES, points, i);
            if (cp.compare(GT, 127).anyTrue()) {
                E2Encoder.classifyScalar(points, kinds, i, i + lanes);
                continue;
            }
            // Unsigned subtraction tests both ends of the range in one comparison.
            var letters = cp.or(32).sub('a').compare(ULE, 'z' - 'a');
            var digits = cp.sub('0').compare(ULE, 9);
            var spaces = cp.sub('\t').compare(ULE, '\r' - '\t').or(cp.eq(' '));
            IntVector.zero(SPECIES).blend(LETTER, letters).blend(NUMBER, digits)
                    .blend(SPACE, spaces).intoArray(kinds, i);
            accelerated += lanes;
        }
        E2Encoder.classifyScalar(points, kinds, limit, count);
        return accelerated;
    }
}
