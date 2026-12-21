package net.follis.goldenscarabmod.entity.servant;

import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantPart;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantTrait;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Merges the traits of all the parts of a servant. Opposite traits cancel one for one:
 * LIGHT + HEAVY leaves nothing, but two LIGHT parts and one HEAVY part leave one LIGHT.
 * Add a pair to OPPOSITES to make more traits cancel (both directions).
 */
public final class ServantTraits {
    private static final Map<ServantTrait, ServantTrait> OPPOSITES = new EnumMap<>(ServantTrait.class);
    static {
        pair(ServantTrait.LIGHT, ServantTrait.HEAVY);
        pair(ServantTrait.DEFT, ServantTrait.CLUMSY);
    }
    private static void pair(ServantTrait a, ServantTrait b) { OPPOSITES.put(a, b); OPPOSITES.put(b, a); }

    /** The traits left after cancelling. A part counts once for a trait, even if it lists it twice. */
    public static Set<ServantTrait> net(Iterable<ServantPart> parts) {
        Map<ServantTrait, Integer> count = new EnumMap<>(ServantTrait.class);
        for (ServantPart p : parts) {
            for (ServantTrait t : new HashSet<>(p.traits())) count.merge(t, 1, Integer::sum);
        }
        Set<ServantTrait> out = EnumSet.noneOf(ServantTrait.class);
        for (Map.Entry<ServantTrait, Integer> e : count.entrySet()) {
            ServantTrait opposite = OPPOSITES.get(e.getKey());
            int left = e.getValue() - (opposite == null ? 0 : count.getOrDefault(opposite, 0));
            if (left > 0) out.add(e.getKey());
        }
        return out;
    }

    private ServantTraits() {}
}
