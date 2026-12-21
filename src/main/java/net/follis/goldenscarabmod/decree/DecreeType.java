package net.follis.goldenscarabmod.decree;

import net.follis.goldenscarabmod.block.entity.custom.DecreeBlockEntity;
import net.follis.goldenscarabmod.entity.custom.GoldenServantEntity;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantTrait;
import net.minecraft.block.Block;
import net.minecraft.item.Item;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * One kind of King's Decree. Listed once in DecreeTypes; ModBlocks creates its block and item and binds them here.
 * A servant may take the decree's tasks if it has ALL the traits in {@code all}, at least one of
 * {@code any} (when that is not empty) and NONE of {@code forbidden}.
 */
public abstract class DecreeType {
    private final String id;
    private final Set<ServantTrait> all, any, forbidden;
    private Block block;
    private Item item;

    protected DecreeType(String id, Set<ServantTrait> all, Set<ServantTrait> any) {
        this(id, all, any, EnumSet.noneOf(ServantTrait.class));
    }

    protected DecreeType(String id, Set<ServantTrait> all, Set<ServantTrait> any, Set<ServantTrait> forbidden) {
        this.id = id;
        this.all = all;
        this.any = any;
        this.forbidden = forbidden;
    }

    public String id() { return id; }
    public Block block() { return block; }
    public Item item() { return item; }
    public void bind(Block block, Item item) { this.block = block; this.item = item; }

    public Set<ServantTrait> required() { return all; }
    public Set<ServantTrait> requiredAny() { return any; }
    public Set<ServantTrait> forbidden() { return forbidden; }

    public boolean allows(GoldenServantEntity servant) {
        for (ServantTrait t : forbidden) if (servant.hasTrait(t)) return false;
        for (ServantTrait t : all) if (!servant.hasTrait(t)) return false;
        if (any.isEmpty()) return true;
        for (ServantTrait t : any) if (servant.hasTrait(t)) return true;
        return false;
    }

    /** On/off settings shown in the decree's screen. Lang key: decree.goldenscarabmod.option.<id>.<name>. */
    public List<String> options() { return List.of(); }
    /** Bit i = option i is on by default. */
    public int defaultOptions() { return 0; }

    /** A task for this servant at this decree, or empty if there is nothing to do right now. Server side. */
    public abstract Optional<ServantTask> createTask(GoldenServantEntity servant, DecreeBlockEntity decree);
}
