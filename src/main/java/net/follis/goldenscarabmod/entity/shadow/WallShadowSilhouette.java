package net.follis.goldenscarabmod.entity.shadow;

import net.follis.goldenscarabmod.GoldenScarabMod;
import net.minecraft.util.Identifier;

/**
 * A shape the shadows can take. One enum constant = one texture + its sizes.
 *
 * HOW IT IS DRAWN: the PNG is cut into texels ("parts"), one per pixel, and every opaque texel is laid
 * onto the surface as its own little square (1 / pixelsPerBlock blocks wide). With 16 pixels per block a
 * shadow pixel is exactly as big as a pixel of a block texture. Only the ALPHA channel matters (the
 * renderer tints it black), and hard edges are fine - this is pixel art.
 *
 * TO ADD A NEW SHAPE
 *  1. Draw a PNG, transparent background, the figure standing upright with its FEET at the bottom,
 *     and leave `margin` transparent pixels below the feet.
 *  2. Put it in assets/goldenscarabmod/textures/entity/wall_shadow/<id>.png
 *  3. Add a constant below: (id, texture width px, texture height px, pixels per block, margin px below
 *     the feet, hitbox width, hitbox height). The hitbox sizes are in blocks.
 *
 * The hitbox values below match the drawn figure (player: 16 x 32 pixels = 1 x 2 blocks); make them
 * smaller if you want the shadow to be harder to hit than it looks.
 *
 * Kept free of client classes on purpose: the entity (common side) reads sizes from here.
 */
public enum WallShadowSilhouette {
    //         id          texW texH px/block margin hitW  hitH
    PLAYER  ("player",    20,  36,  16f,     2,     1.00f, 2.00f),
    ENDERMAN("enderman",  18,  50,  16f,     2,     0.875f, 2.875f),
    PIRATINGAANGA("piratingaanga",  16,  16,  16f,     2,     0.875f, 0.875f);

    private final String id;
    private final Identifier texture;
    private final int texWidth;
    private final int texHeight;
    private final float pixelsPerBlock;
    private final float width;
    private final float height;
    private final float hitWidth;
    private final float hitHeight;
    private final float feetBelowCenter;

    WallShadowSilhouette(String id, int texW, int texH, float pixelsPerBlock, int marginPx, float hitWidth, float hitHeight) {
        this.id = id;
        this.texture = Identifier.of(GoldenScarabMod.MOD_ID, "textures/entity/wall_shadow/" + id + ".png");
        this.texWidth = texW;
        this.texHeight = texH;
        this.pixelsPerBlock = pixelsPerBlock;
        this.width = texW / pixelsPerBlock;
        this.height = texH / pixelsPerBlock;
        this.hitWidth = hitWidth;
        this.hitHeight = hitHeight;
        this.feetBelowCenter = (texH * 0.5f - marginPx) / pixelsPerBlock;
    }

    public String id() { return id; }
    public Identifier texture() { return texture; }
    public int texWidth() { return texWidth; }
    public int texHeight() { return texHeight; }
    public float pixelsPerBlock() { return pixelsPerBlock; }
    /** Size of the whole texture in blocks (at scale 1). */
    public float width() { return width; }
    public float height() { return height; }
    /** Size of the hitbox, in blocks (at scale 1). */
    public float hitWidth() { return hitWidth; }
    public float hitHeight() { return hitHeight; }
    /** Distance from the texture's centre down to the figure's feet, in blocks. */
    public float feetBelowCenter() { return feetBelowCenter; }

    public static WallShadowSilhouette byOrdinal(int ordinal) {
        WallShadowSilhouette[] all = values();
        return all[Math.floorMod(ordinal, all.length)];
    }

    public static WallShadowSilhouette byId(String id) {
        for (WallShadowSilhouette s : values()) {
            if (s.id.equals(id)) return s;
        }
        return PLAYER;
    }
}