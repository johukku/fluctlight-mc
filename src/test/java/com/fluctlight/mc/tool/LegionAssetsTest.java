package com.fluctlight.mc.tool;

import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Words, sounds, models and textures: whatever the game would only complain about in a log that nobody reads. */
class LegionAssetsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/flickermark");
    private static final Path REGISTRY = Path.of("src/main/java/com/fluctlight/mc/registry");
    private static final String OURS = "flickermark:";

    @Test
    void bothLanguagesKnowTheSameWords() throws IOException {
        JsonObject english = json(ASSETS.resolve("lang/en_us.json"));
        JsonObject japanese = json(ASSETS.resolve("lang/ja_jp.json"));
        assertEquals(new TreeSet<>(english.keySet()), new TreeSet<>(japanese.keySet()));
        for (String key : english.keySet()) {
            assertFalse(english.get(key).getAsString().isBlank(), key);
            assertFalse(japanese.get(key).getAsString().isBlank(), key);
            assertEquals(placeholders(english.get(key).getAsString()), placeholders(japanese.get(key).getAsString()), key);
        }
    }

    @Test
    void soldiersAndTheirArmsHaveNames() throws IOException {
        for (JsonObject words : languages()) {
            for (String soldier : soldiers()) {
                assertTrue(words.has("entity.flickermark." + soldier), soldier);
            }
            assertTrue(words.has("entity.flickermark.battle_banner"));
            assertTrue(words.has("entity.flickermark.white_warhorse"));
            assertTrue(words.has("entity.flickermark.realm_bolt"));
            for (String item : items()) {
                assertTrue(words.has("item.flickermark." + item) || words.has("block.flickermark." + item), item);
            }
            for (String arm : arms()) {
                assertTrue(words.has("item.flickermark." + arm + ".lore"), arm);
            }
        }
    }

    @Test
    void everyVoiceHasASoundAndASubtitle() throws IOException {
        JsonObject sounds = json(ASSETS.resolve("sounds.json"));
        List<String> voices = find("voice\\(\"([a-z_.]+)\"\\)", REGISTRY.resolve("ModSounds.java"));
        assertTrue(voices.stream().anyMatch(v -> v.startsWith("legion.")));
        for (String voice : voices) {
            assertTrue(sounds.has(voice), voice);
            JsonObject entry = sounds.getAsJsonObject(voice);
            String subtitle = entry.get("subtitle").getAsString();
            for (JsonObject words : languages()) {
                assertTrue(words.has(subtitle), subtitle);
            }
            JsonArray variants = entry.getAsJsonArray("sounds");
            assertFalse(variants.isEmpty(), voice);
            for (JsonElement e : variants) {
                JsonObject variant = e.getAsJsonObject();
                // Without the type the game would look for a file of that name. That is meant where a sound has to carry farther than its event
                if (!variant.has("attenuation_distance")) {
                    assertEquals("event", variant.get("type").getAsString(), voice);
                }
                assertTrue(variant.get("name").getAsString().startsWith("minecraft:"), voice);
                for (String number : new String[]{"volume", "pitch", "weight"}) {
                    assertTrue(!variant.has(number) || variant.get(number).getAsFloat() > 0.0f, voice + " " + number);
                }
            }
        }
        assertEquals(new TreeSet<>(voices), new TreeSet<>(sounds.keySet()), "entries that nobody plays");
    }

    @Test
    void everyItemHasAModelThatTheGameCanRead() throws IOException {
        for (String item : items()) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + item + ".json")), item);
        }
        List<Path> models;
        try (Stream<Path> files = Files.list(ASSETS.resolve("models/item"))) {
            models = files.filter(p -> p.toString().endsWith(".json")).toList();
        }
        for (Path file : models) {
            check(file.getFileName().toString(), json(file));
        }
    }

    @Test
    void shieldsAndCrossbowAnswerToTheirHolder() throws IOException {
        for (String shield : new String[]{"vigil_shield", "obsidian_shield"}) {
            assertEquals(Set.of("minecraft:blocking"), predicates(shield), shield);
        }
        assertEquals(Set.of("minecraft:pulling", "minecraft:pull", "minecraft:charged", "minecraft:firework"), predicates("silent_crossbow"));
    }

    @Test
    void everySoldierHasItsFourSkins() throws IOException {
        for (String soldier : soldiers()) {
            for (String layer : new String[]{"", "_glow", "_filigree", "_mud"}) {
                String name = "entity/legion/" + soldier + layer;
                BufferedImage skin = image(name);
                assertEquals(128, skin.getWidth(), name);
                assertEquals(128, skin.getHeight(), name);
            }
        }
        assertEquals(32, image("entity/legion/realm_bolt").getWidth());
    }

    // ---- Models ---------------------------------------------------------------------------------------

    private static void check(String file, JsonObject model) throws IOException {
        if (model.has("parent")) {
            assertModelExists(file, model.get("parent").getAsString());
        }
        if (model.has("textures")) {
            for (Map.Entry<String, JsonElement> texture : model.getAsJsonObject("textures").entrySet()) {
                String name = texture.getValue().getAsString();
                if (name.startsWith(OURS)) {
                    BufferedImage image = image(name.substring(OURS.length()));
                    assertEquals(image.getWidth(), image.getHeight(), name);
                    assertEquals(1, Integer.bitCount(image.getWidth()), name + ": anything but a power of two blurs the whole atlas");
                }
            }
        }
        if (model.has("elements")) {
            for (JsonElement e : model.getAsJsonArray("elements")) {
                checkElement(file, model, e.getAsJsonObject());
            }
        }
        if (model.has("overrides")) {
            for (JsonElement e : model.getAsJsonArray("overrides")) {
                assertModelExists(file, e.getAsJsonObject().get("model").getAsString());
            }
        }
        if (model.has("display")) {
            for (Map.Entry<String, JsonElement> e : model.getAsJsonObject("display").entrySet()) {
                String where = file + " " + e.getKey();
                // The game cuts off whatever is larger, and says nothing
                inside(where, e.getValue().getAsJsonObject().getAsJsonArray("translation"), -80.0, 80.0);
                inside(where, e.getValue().getAsJsonObject().getAsJsonArray("scale"), -4.0, 4.0);
            }
        }
        if (model.has("base")) {
            check(file, model.getAsJsonObject("base"));
        }
        if (model.has("perspectives")) {
            for (Map.Entry<String, JsonElement> e : model.getAsJsonObject("perspectives").entrySet()) {
                check(file, e.getValue().getAsJsonObject());
            }
        }
    }

    private static void checkElement(String file, JsonObject model, JsonObject element) {
        JsonArray from = element.getAsJsonArray("from");
        JsonArray to = element.getAsJsonArray("to");
        inside(file, from, -16.0, 32.0);
        inside(file, to, -16.0, 32.0);
        for (int i = 0; i < 3; i++) {
            assertTrue(from.get(i).getAsDouble() <= to.get(i).getAsDouble(), file + " " + element);
        }
        if (element.has("rotation")) {
            double angle = Math.abs(element.getAsJsonObject("rotation").get("angle").getAsDouble());
            assertTrue(angle == 0.0 || angle == 22.5 || angle == 45.0, file + " " + angle);
        }
        JsonObject faces = element.getAsJsonObject("faces");
        assertFalse(faces.isEmpty(), file);
        for (Map.Entry<String, JsonElement> face : faces.entrySet()) {
            JsonObject f = face.getValue().getAsJsonObject();
            if (f.has("uv")) {
                inside(file, f.getAsJsonArray("uv"), 0.0, 16.0);
            }
            String texture = f.get("texture").getAsString();
            assertTrue(texture.startsWith("#") && model.getAsJsonObject("textures").has(texture.substring(1)), file + " " + texture);
        }
    }

    private static void inside(String where, JsonArray numbers, double least, double most) {
        for (JsonElement n : numbers) {
            assertTrue(n.getAsDouble() >= least && n.getAsDouble() <= most, where + " " + numbers);
        }
    }

    private static void assertModelExists(String user, String name) {
        if (name.startsWith(OURS)) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/" + name.substring(OURS.length()) + ".json")), user + " needs " + name);
        }
    }

    private static Set<String> predicates(String item) throws IOException {
        Set<String> out = new TreeSet<>();
        for (JsonElement e : json(ASSETS.resolve("models/item/" + item + ".json")).getAsJsonArray("overrides")) {
            out.addAll(e.getAsJsonObject().getAsJsonObject("predicate").keySet());
        }
        return out;
    }

    // ---- Files ----------------------------------------------------------------------------------------

    /** Every item that is registered, read from the source: the registry itself only lives in a running game. */
    private static List<String> items() throws IOException {
        Path source = REGISTRY.resolve("ModItems.java");
        List<String> out = new ArrayList<>(find("ITEMS\\.register(?:Simple(?:Block)?Item)?\\(\"([a-z_]+)\"", source));
        for (String soldier : find("=\\s+egg\\([^\"]*\"([a-z_]+)\"", source)) {
            out.add(soldier + "_spawn_egg");
        }
        assertTrue(out.containsAll(arms()), out.toString());
        assertEquals(soldiers().size() + 1, out.stream().filter(i -> i.endsWith("_spawn_egg")).count(), out.toString());
        return out;
    }

    /** One for each class, and two for the one that both armies have. */
    private static List<String> soldiers() {
        List<String> out = new ArrayList<>();
        for (LegionClass c : LegionClass.values()) {
            if (c.nation() == NationId.NONE) {
                out.add(c.key(NationId.CANDELIS));
                out.add(c.key(NationId.ORDVARG));
            } else {
                out.add(c.key());
            }
        }
        return out;
    }

    private static List<String> arms() {
        return List.of("lampbearer_lance", "lampbearer_longsword", "vigil_shield", "obsidian_shield", "irongate_halberd", "obsidian_cleaver", "silent_crossbow",
                "candelis_great_banner", "ordvarg_great_banner");
    }

    private static List<JsonObject> languages() throws IOException {
        return List.of(json(ASSETS.resolve("lang/en_us.json")), json(ASSETS.resolve("lang/ja_jp.json")));
    }

    /** In any order: Japanese may name them the other way round only with numbered ones, and nobody uses those yet. */
    private static List<String> placeholders(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("%[sd%]").matcher(text);
        while (m.find()) {
            out.add(m.group());
        }
        return out;
    }

    private static List<String> find(String pattern, Path file) throws IOException {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile(pattern).matcher(Files.readString(file));
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static BufferedImage image(String name) throws IOException {
        Path file = ASSETS.resolve("textures/" + name + ".png");
        assertTrue(Files.isRegularFile(file), "missing " + file);
        BufferedImage image = ImageIO.read(file.toFile());
        assertNotNull(image, file.toString());
        return image;
    }
}
