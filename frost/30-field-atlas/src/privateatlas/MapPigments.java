package privateatlas;

import com.mojang.blaze3d.platform.NativeImage;
import hunternif.mc.impl.atlas.client.SubTile;
import hunternif.mc.impl.atlas.client.TileTextureMap;
import hunternif.mc.impl.atlas.client.texture.ITexture;
import hunternif.mc.impl.atlas.client.texture.TileTexture;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Reuses the active ink sprites and paints only the subtiles Antique Atlas already draws. */
@EventBusSubscriber(modid="frost_private_atlas", value=Dist.CLIENT)
public final class MapPigments {
    private static final int COLUMNS = 4;
    private static final int ROWS = 6;
    private static final int TILE_PIXELS = 8;
    private static final int SHEET_WIDTH = COLUMNS * TILE_PIXELS;
    private static final int SHEET_HEIGHT = ROWS * TILE_PIXELS;
    private static final int CACHE_LIMIT = 256;
    private static final Map<Skin, Optional<TileTexture>> textures = new HashMap<>();
    private static boolean enabled = true;
    private static int generation;
    static int generation(){return generation;}
    static boolean alpine(ResourceLocation tile){
        var p=Pigment.forTile(tile);
        return p==Pigment.SNOW||p==Pigment.WINTER_WOOD;
    }
    static boolean terrain(ResourceLocation tile){
        var p=Pigment.forTile(tile);
        return p!=null&&p!=Pigment.WATER&&p!=Pigment.ICE&&p!=Pigment.EMBERS;
    }

    private record Skin(ResourceLocation source, Pigment pigment) {}

    private enum Pigment {
        WATER(0x539fb0, 0x214c62, 223),
        ICE(0xaddce4, 0x49778b, 224),
        SNOW(0xeff3f2, 0x505c6e, 231),
        WINTER_WOOD(0xb5cfc4, 0x285552, 211),
        FOREST(0x83a96b, 0x284935, 201),
        CONIFER(0x6a9c87, 0x204d47, 207),
        JUNGLE(0x6a9659, 0x305333, 209),
        FIELD(0xcad388, 0x68653a, 167),
        SWAMP(0x8f9b70, 0x394f37, 193),
        SHORE(0xdac392, 0x806444, 150),
        SAND(0xe0b874, 0x805332, 190),
        STONE(0xb6a99b, 0x4f4641, 202),
        BADLANDS(0xc98e72, 0x774838, 194),
        EMBERS(0xc35f41, 0x742f2a, 195),
        ASH(0x9e8c85, 0x604840, 185),
        END(0xbeb3cf, 0x544567, 185);

        final int wash, ink, strength;

        Pigment(int wash, int ink, int strength) {
            this.wash = wash;
            this.ink = ink;
            this.strength = strength;
        }

        static Pigment forTile(ResourceLocation tile) {
            var set = TileTextureMap.instance().getTextureSet(tile).name;
            if (!set.getNamespace().equals("antiqueatlas")) return null;
            return switch (set.getPath()) {
                case "water" -> WATER;
                case "ice", "ice_spikes" -> ICE;
                case "snow", "snow_hills", "mountains_snow_caps" -> SNOW;
                case "snow_pines", "snow_pines_hills" -> WINTER_WOOD;
                case "forest", "forest_hills", "dense_forest", "dense_forest_hills", "forest_flowers",
                     "sparse_forest", "sparse_forest_hills", "birch", "birch_hills", "tall_birch",
                     "tall_birch_hills", "dense_birch" -> FOREST;
                case "pines", "pines_hills", "mega_taiga", "mega_taiga_hills",
                     "mega_spruce", "mega_spruce_hills" -> CONIFER;
                case "jungle", "jungle_hills", "jungle_cliffs", "jungle_edge", "jungle_edge_hills" -> JUNGLE;
                case "plains", "sunflowers", "hills", "savanna", "savanna_cliffs", "plateau_savanna",
                     "plateau_savanna_m", "farmland_small", "farmland_large" -> FIELD;
                case "swamp", "swamp_water", "swamp_hills" -> SWAMP;
                case "shore", "rock_shore" -> SHORE;
                case "desert", "desert_hills" -> SAND;
                case "mountains", "mountains_naked", "mountains_all", "ravine", "cave_walls" -> STONE;
                case "mesa", "bryce", "plateau_mesa", "plateau_mesa_low", "plateau_mesa_trees",
                     "plateau_mesa_trees_low", "mushroom" -> BADLANDS;
                case "lava", "lava_shore" -> EMBERS;
                case "basalt_deltas", "soul_sand_valley" -> ASH;
                case "end_island", "end_island_plants" -> END;
                default -> null;
            };
        }
    }

    @SubscribeEvent
    public static void onRegisterReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            var mc = Minecraft.getInstance();
            for (var entry : textures.values()) entry.map(TileTexture::getTexture).ifPresent(mc.getTextureManager()::release);
            textures.clear();generation++;
        });
    }

    static int overview(ResourceLocation tile,int light) {
        Pigment p=Pigment.forTile(tile);
        if(p==null)return 0xffaa9873;
        // The small-scale sepia layer must still identify coasts and vegetation.
        int ink=switch(p){
            case WATER,EMBERS -> 0x7d6953;
            case SWAMP,FOREST,JUNGLE,WINTER_WOOD,CONIFER -> 0xa48960;
            case STONE,BADLANDS,ASH -> 0xb99d73;
            case SNOW,ICE -> 0xe7dcbf;
            default -> 0xd8c092;
        };
        return light(enabled?p.wash:ink,light);
    }
    static int light(int rgb,int light){
        int c=0xff000000;
        for(int i=0;i<24;i+=8)c|=((rgb>>i&255)*light/255)<<i;
        return c;
    }

    static boolean enabled() { return enabled; }

    static void toggle() { enabled = !enabled; }

    public static boolean draw(GuiGraphics graphics, ITexture original, SubTile tile, int size) {
        var colored = textureFor(original, tile);
        if (colored == original) return false;
        var pigment = Pigment.forTile(tile.tile);
        if (pigment != Pigment.WATER && pigment != Pigment.ICE && pigment != Pigment.EMBERS
            && MapRelief.draw(graphics, colored.getTexture(), tile, size)) return true;
        graphics.blit(colored.getTexture(), tile.x * size, tile.y * size, size, size,
                tile.getTextureU() * TILE_PIXELS, tile.getTextureV() * TILE_PIXELS,
                TILE_PIXELS, TILE_PIXELS, SHEET_WIDTH, SHEET_HEIGHT);
        return true;
    }

    /** The book screen and the held map use the same pigment and texture cache. */
    public static ITexture textureFor(ITexture original, SubTile tile) {
        if (!enabled || tile.tile == null) return original;
        var source = original.getTexture();
        if (!source.getNamespace().equals("antiqueatlas") || !source.getPath().startsWith("textures/gui/tiles/")) {
            return original;
        }
        var pigment = Pigment.forTile(tile.tile);
        if (pigment == null) return original;
        var key = new Skin(source, pigment);
        var colored = textures.get(key);
        if (colored == null) {
            if (textures.size() >= CACHE_LIMIT) return original;
            colored = create(key);
            textures.put(key, colored);
        }
        return colored.isPresent() ? colored.get() : original;
    }

    private static Optional<TileTexture> create(Skin skin) {
        var mc = Minecraft.getInstance();
        try (var stream = mc.getResourceManager().open(skin.source);
             var source = NativeImage.read(stream)) {
            // Leave color artwork and larger replacement textures to the active resource pack.
            if (source.getWidth() != SHEET_WIDTH || source.getHeight() != SHEET_HEIGHT) return Optional.empty();
            for (int y = 0; y < SHEET_HEIGHT; y++) {
                for (int x = 0; x < SHEET_WIDTH; x++) {
                    int pixel = source.getPixelRGBA(x, y);
                    if (pixel >>> 24 != 0 && (pixel & 0x00ffffff) != 0x00000033) return Optional.empty();
                }
            }
            var colored = new NativeImage(SHEET_WIDTH, SHEET_HEIGHT, false);
            for (int y = 0; y < SHEET_HEIGHT; y++) {
                for (int x = 0; x < SHEET_WIDTH; x++) {
                    int strength = Math.round(skin.pigment.strength * coverage(x, y));
                    int inkAlpha = source.getPixelRGBA(x, y) >>> 24;
                    colored.setPixelRGBA(x, y, composite(skin.pigment, inkAlpha, strength, x, y));
                }
            }
            var gpuTexture = new DynamicTexture(colored);
            return Optional.of(new TileTexture(mc.getTextureManager().register("frost_atlas_terrain", gpuTexture)));
        } catch (IOException ex) {
            return Optional.empty();
        }
    }

    // Mirrors the native spritesheet layout: corners, straight banks and the four solid quarters.
    private static float coverage(int x, int y) {
        int col = x / TILE_PIXELS, row = y / TILE_PIXELS;
        float px = (x % TILE_PIXELS + 0.5f) / TILE_PIXELS;
        float py = (y % TILE_PIXELS + 0.5f) / TILE_PIXELS;
        if (row < 2) {
            if (col < 2) {
                // A biome occupying a single isolated tile still carries the local ink
                // (a pond is water). Fade the round wash to keep its neighbours distinct.
                float dx = col + px - 1f, dy = row + py - 1f;
                return fade(1f - (float)Math.sqrt(dx * dx + dy * dy), -0.02f, 0.39f);
            }
            float inwardX = col == 2 ? px : 1f - px;
            float inwardY = row == 0 ? py : 1f - py;
            return fade(Math.max(inwardX, inwardY), 0.18f, 0.50f);
        }
        boolean side = col == 0 || col == COLUMNS - 1;
        boolean cap = row == 2 || row == ROWS - 1;
        float inwardX = col == 0 ? px : 1f - px;
        float inwardY = row == 2 ? py : 1f - py;
        if (side && cap) return fade(inwardX + inwardY, 0.28f, 0.83f);
        if (side) return fade(inwardX, 0.06f, 0.40f);
        if (cap) return fade(inwardY, 0.06f, 0.40f);
        return 1f;
    }

    private static float fade(float value, float start, float end) {
        float t = Math.clamp((value - start) / (end - start), 0f, 1f);
        return 0.18f + 0.82f * t * t * (3f - 2f * t);
    }

    private static int composite(Pigment pigment, int inkAlpha, int washAlpha, int x, int y) {
        int background = (washAlpha * (255 - inkAlpha) + 127) / 255;
        int alpha = inkAlpha + background;
        if (alpha == 0) return 0;
        int grain = ((x * 3 + y * 5 + (x ^ y) * 7) & 7) - 3;
        int red = channel(pigment, 16, inkAlpha, background, alpha, grain);
        int green = channel(pigment, 8, inkAlpha, background, alpha, grain);
        int blue = channel(pigment, 0, inkAlpha, background, alpha, grain);
        // NativeImage stores bytes in ABGR order.
        return alpha << 24 | blue << 16 | green << 8 | red;
    }

    private static int channel(Pigment pigment, int shift, int ink, int wash, int total, int grain) {
        int dry = pigment.ink >> shift & 255;
        int wet = Math.clamp((pigment.wash >> shift & 255) + grain, 0, 255);
        return (dry * ink + wet * wash + total / 2) / total;
    }

    private MapPigments() {}
}
