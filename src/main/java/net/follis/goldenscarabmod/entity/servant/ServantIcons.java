package net.follis.goldenscarabmod.entity.servant;

import net.follis.goldenscarabmod.entity.servant.ServantCommon.ServantPart;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Finds a part's icon: the PNG next to its shape JSON, assets/<ns>/servant_shapes/<name>.png. */
public final class ServantIcons {
    public record Icon(Identifier texture, int width, int height) {}

    private static final Map<Identifier, Optional<Icon>> CACHE = new HashMap<>();

    public static void clear() { CACHE.clear(); }

    /** Parts with a shape use the shape's name; parts without one (materials) use their own id. */
    public static Optional<Icon> of(ServantPart part, Identifier partId) {
        Identifier name = part.shape().orElse(partId);
        return CACHE.computeIfAbsent(name,
                n -> load(Identifier.of(n.getNamespace(), "servant_shapes/" + n.getPath() + ".png")));
    }

    private static Optional<Icon> load(Identifier file) {
        Optional<Resource> res = MinecraftClient.getInstance().getResourceManager().getResource(file);
        if (res.isEmpty()) return Optional.empty();
        try (InputStream in = res.get().getInputStream(); NativeImage img = NativeImage.read(in)) {
            return Optional.of(new Icon(file, img.getWidth(), img.getHeight()));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private ServantIcons() {}
}