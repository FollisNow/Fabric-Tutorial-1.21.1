package net.follis.goldenscarabmod.entity.servant;

import com.google.gson.*;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.follis.goldenscarabmod.GoldenScarabMod;
import net.follis.goldenscarabmod.entity.servant.ServantCommon.*;
import net.minecraft.client.model.*;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.JsonHelper;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ServantShapeLoader implements SimpleSynchronousResourceReloadListener {
    private static final String DIR = "servant_shapes";

    @Override
    public Identifier getFabricId() { return Identifier.of(GoldenScarabMod.MOD_ID, DIR); }

    @Override
    public void reload(ResourceManager manager) {
        ServantIcons.clear();
        Map<Identifier, ServantShape> out = new LinkedHashMap<>();
        for (var e : manager.findResources(DIR, id -> id.getPath().endsWith(".json")).entrySet()) {
            Identifier file = e.getKey();
            String path = file.getPath();
            Identifier id = Identifier.of(file.getNamespace(),
                    path.substring(DIR.length() + 1, path.length() - ".json".length()));
            try (Reader reader = e.getValue().getReader()) {
                out.put(id, parse(manager, id, JsonHelper.deserialize(reader)));
            } catch (Exception ex) {
                GoldenScarabMod.LOGGER.error("Invalid servant shape {}", file, ex);
            }
        }
        ServantShapes.replaceAll(out);
        GoldenScarabMod.LOGGER.info("Loaded {} servant shapes", out.size());
    }

    private static ServantShape parse(ResourceManager manager, Identifier id, JsonObject json) {
        ServantSlot slot = ServantSlot.valueOf(JsonHelper.getString(json, "slot").toUpperCase(Locale.ROOT));
        boolean mirrored = JsonHelper.getBoolean(json, "mirrored", false);
        JsonArray bones = JsonHelper.getArray(json, "bones");

        Identifier texture = json.has("texture")
                ? Identifier.of(JsonHelper.getString(json, "texture"))
                : Identifier.of(id.getNamespace(), "textures/entity/golden_servant/" + id.getPath() + ".png");

        // The PNG is always two halves: base on the left, features on the right. Any resolution works.
        int imgW = 0, imgH = 0;
        try (InputStream in = manager.open(texture); NativeImage img = NativeImage.read(in)) {
            imgW = img.getWidth();
            imgH = img.getHeight();
        } catch (IOException ex) {
            GoldenScarabMod.LOGGER.warn("Servant shape {} has no texture at {}", id, texture);
        }

        // Size of ONE sheet in modeled units: texture_size if given, otherwise half the PNG width.
        int sheetW, sheetH;
        if (json.has("texture_size")) {
            JsonArray size = JsonHelper.getArray(json, "texture_size");
            sheetW = size.get(0).getAsInt();
            sheetH = size.get(1).getAsInt();
        } else if (imgW > 0) {
            sheetW = imgW / 2;
            sheetH = imgH;
        } else {
            throw new JsonSyntaxException("No texture_size, and no PNG to read one from");
        }
        if (imgW > 0 && (long) imgW * sheetH != 2L * sheetW * imgH) {
            GoldenScarabMod.LOGGER.warn("Servant shape {}: the PNG is {}x{} but a doubled {}x{} sheet was expected; "
                    + "the UVs will look stretched", id, imgW, imgH, sheetW, sheetH);
        }

        // Baked in sheet units, not PNG pixels, so any PNG resolution maps the same way.
        ModelPart root = bake(bones, 0, sheetW * 2, sheetH);
        ModelPart features = bake(bones, sheetW, sheetW * 2, sheetH);
        return new ServantShape(id, slot, mirrored, root, features, texture, parseAnimator(json), parseParticles(json));
    }

    private static ModelPart bake(JsonArray bones, int uOffset, int texW, int texH) {
        ModelData data = new ModelData();
        parseBones(data.getRoot(), bones, uOffset);
        return TexturedModelData.of(data, texW, texH).createModel();
    }

    private static void parseBones(ModelPartData parent, JsonArray bones, int uOffset) {
        for (JsonElement el : bones) {
            JsonObject bone = el.getAsJsonObject();

            ModelPartBuilder builder = ModelPartBuilder.create();
            if (bone.has("cubes")) {
                for (JsonElement c : bone.getAsJsonArray("cubes")) {
                    JsonObject cube = c.getAsJsonObject();
                    float[] uv = floats(cube, "uv", 2, null);
                    float[] off = floats(cube, "offset", 3, null);
                    float[] sz = floats(cube, "size", 3, null);
                    builder.uv((int) uv[0] + uOffset, (int) uv[1])
                            .mirrored(JsonHelper.getBoolean(cube, "mirror", false))
                            .cuboid(off[0], off[1], off[2], sz[0], sz[1], sz[2],
                                    new Dilation(JsonHelper.getFloat(cube, "inflate", 0.0F)));
                }
            }

            float[] p = floats(bone, "pivot", 3, new float[3]);
            float[] r = floats(bone, "rotation", 3, new float[3]);
            ModelPartData child = parent.addChild(JsonHelper.getString(bone, "name"), builder,
                    ModelTransform.of(p[0], p[1], p[2], r[0], r[1], r[2]));

            if (bone.has("children")) parseBones(child, bone.getAsJsonArray("children"), uOffset);
        }
    }

    private static ServantAnimator parseAnimator(JsonObject json) {
        if (!json.has("animation")) return ServantAnimator.NONE;
        JsonObject a = JsonHelper.getObject(json, "animation");
        return switch (JsonHelper.getString(a, "type", "none")) {
            case "biped" -> ServantAnimator.biped(JsonHelper.getString(a, "left", ""), JsonHelper.getString(a, "right", ""));
            case "spin" -> ServantAnimator.spin(JsonHelper.getString(a, "part", ""), JsonHelper.getFloat(a, "factor", 1.0F));
            default -> ServantAnimator.NONE;
        };
    }

    private static List<ParticleEmitter> parseParticles(JsonObject json) {
        if (!json.has("particles")) return List.of();
        List<ParticleEmitter> out = new ArrayList<>();
        for (JsonElement el : JsonHelper.getArray(json, "particles")) {
            JsonObject o = el.getAsJsonObject();
            Identifier typeId = Identifier.of(JsonHelper.getString(o, "type"));
            if (!(Registries.PARTICLE_TYPE.get(typeId) instanceof SimpleParticleType effect)) {
                GoldenScarabMod.LOGGER.warn("Servant particle {} is missing or needs parameters; skipped", typeId);
                continue;
            }
            out.add(new ParticleEmitter(effect,
                    floats(o, "offset", 3, new float[3]),
                    floats(o, "spread", 3, new float[3]),
                    floats(o, "velocity", 3, new float[3]),
                    JsonHelper.getFloat(o, "rate", 1.0F),
                    JsonHelper.getBoolean(o, "only_when_moving", false)));
        }
        return out;
    }

    private static float[] floats(JsonObject o, String key, int n, float[] fallback) {
        if (!o.has(key)) {
            if (fallback != null) return fallback;
            throw new JsonSyntaxException("Missing '" + key + "'");
        }
        JsonArray arr = o.getAsJsonArray(key);
        if (arr.size() != n) throw new JsonSyntaxException("'" + key + "' needs " + n + " values");
        float[] out = new float[n];
        for (int i = 0; i < n; i++) out[i] = arr.get(i).getAsFloat();
        return out;
    }
}