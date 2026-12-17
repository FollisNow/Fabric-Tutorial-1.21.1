package net.follis.goldenscarabmod.entity.shadow;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Reads which pixels of a silhouette texture are opaque, so only those are drawn.
 * Reloaded automatically with the resource packs (F3+T). If a texture cannot be read, every pixel is
 * drawn and the GPU simply discards the transparent ones.
 */
public final class SilhouetteMasks {
    public record Mask(int width, int height, BitSet opaque) {
        public boolean isOpaque(int x, int y) {
            return opaque.get(y * width + x);
        }
    }

    private static final Map<WallShadowSilhouette, Mask> CACHE = new EnumMap<>(WallShadowSilhouette.class);

    static {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.of(GoldenScarabMod.MOD_ID, "shadow_silhouette_masks");
            }

            @Override
            public void reload(ResourceManager manager) {
                CACHE.clear();
            }
        });
    }

    private SilhouetteMasks() {}

    public static Mask get(WallShadowSilhouette silhouette) {
        return CACHE.computeIfAbsent(silhouette, SilhouetteMasks::load);
    }

    private static Mask load(WallShadowSilhouette silhouette) {
        Optional<Resource> resource = MinecraftClient.getInstance().getResourceManager().getResource(silhouette.texture());
        if (resource.isPresent()) {
            try (InputStream in = resource.get().getInputStream(); NativeImage image = NativeImage.read(in)) {
                int w = image.getWidth();
                int h = image.getHeight();
                BitSet bits = new BitSet(w * h);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int abgr = image.getColor(x, y);
                        if (((abgr >>> 24) & 0xFF) > 8) bits.set(y * w + x);
                    }
                }
                return new Mask(w, h, bits);
            } catch (Exception ignored) {
                // fall through to "draw everything"
            }
        }
        int w = silhouette.texWidth();
        int h = silhouette.texHeight();
        BitSet all = new BitSet(w * h);
        all.set(0, w * h);
        return new Mask(w, h, all);
    }
}