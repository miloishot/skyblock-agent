package io.github.bogdanvelicu.kelpie.agent.build;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Bounded reader for the Sponge schematic NBT subset (v2 Palette+BlockData, v3 Blocks.Palette/Data). This is a
 * deliberately small, dependency-free parser for trusted local schematic files; it never executes NBT/mod content.
 */
public final class SchematicLoader {
    public static final int MAX_FILE_BYTES = 16 * 1024 * 1024;
    public static final int MAX_SIDE = 512;
    public static final int MAX_VOLUME = 16_000_000;
    public record Entry(int x, int y, int z, String blockId) { }
    public record Schematic(int width, int height, int length, List<Entry> blocks) { }
    public record Loaded(boolean ok, Schematic schematic, String reason) { }
    public record Targets(boolean ok, List<BuildPlanner.Target> targets, String reason) { }
    private SchematicLoader() { }

    public static Loaded load(Path file) {
        try {
            if (file == null || !Files.isRegularFile(file)) return new Loaded(false, null, "file_not_found");
            long size = Files.size(file);
            if (size <= 0 || size > MAX_FILE_BYTES) return new Loaded(false, null, "file_size_out_of_bounds");
            byte[] raw = Files.readAllBytes(file);
            try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(raw)))) {
                int rootType = in.readUnsignedByte();
                if (rootType != 10) return new Loaded(false, null, "root_must_be_compound");
                readString(in);
                Object root = readPayload(in, 10, 0);
                if (!(root instanceof Map<?, ?> rootMap)) return new Loaded(false, null, "invalid_root");
                Object schematicObj = rootMap.get("Schematic");
                Map<?, ?> schematic = schematicObj instanceof Map<?, ?> m ? m : rootMap;
                int width = number(schematic.get("Width")), height = number(schematic.get("Height")), length = number(schematic.get("Length"));
                if (width < 1 || height < 1 || length < 1 || width > MAX_SIDE || height > MAX_SIDE || length > MAX_SIDE)
                    return new Loaded(false, null, "dimensions_out_of_bounds");
                long volumeLong = (long) width * height * length;
                if (volumeLong > MAX_VOLUME) return new Loaded(false, null, "volume_too_large");
                int volume = (int) volumeLong;
                Map<?, ?> blocksContainer = schematic.get("Blocks") instanceof Map<?, ?> bm ? bm : schematic;
                Object paletteObj = blocksContainer.get("Palette");
                if (paletteObj == null) paletteObj = schematic.get("Palette");
                Object dataObj = blocksContainer.get("Data");
                if (dataObj == null) dataObj = schematic.get("BlockData");
                if (!(paletteObj instanceof Map<?, ?> paletteMap) || !(dataObj instanceof byte[] data))
                    return new Loaded(false, null, "missing_palette_or_block_data");
                if (data.length == 0 || data.length > MAX_FILE_BYTES) return new Loaded(false, null, "block_data_size_out_of_bounds");
                Map<Integer, String> palette = new LinkedHashMap<>();
                for (var e : paletteMap.entrySet()) {
                    if (!(e.getKey() instanceof String name) || !(e.getValue() instanceof Number id)) return new Loaded(false, null, "invalid_palette_entry");
                    int pid = id.intValue();
                    if (pid < 0 || pid > 65535 || palette.put(pid, name) != null) return new Loaded(false, null, "invalid_or_duplicate_palette_id");
                }
                List<Entry> entries = new ArrayList<>();
                int[] cursor = {0};
                for (int y = 0; y < height; y++) for (int z = 0; z < length; z++) for (int x = 0; x < width; x++) {
                    int id = readVarInt(data, cursor);
                    if (id < 0) return new Loaded(false, null, "invalid_varint_or_truncated_block_data");
                    String name = palette.get(id);
                    if (name == null) return new Loaded(false, null, "palette_id_missing:" + id);
                    if (name.equals("minecraft:air") || name.equals("minecraft:cave_air") || name.equals("minecraft:void_air")) continue;
                    entries.add(new Entry(x, y, z, name));
                }
                if (entries.size() > 2_500_000) return new Loaded(false, null, "too_many_non_air_blocks");
                return new Loaded(true, new Schematic(width, height, length, List.copyOf(entries)), "loaded_sponge_schematic");
            }
        } catch (IOException | RuntimeException e) {
            return new Loaded(false, null, "corrupt_or_unsupported_nbt:" + e.getClass().getSimpleName());
        }
    }

    /** Convert world-relative local coordinates to BuildPlanner targets; any non-air unsupported block fails closed. */
    public static Targets toTargets(Schematic s, int originX, int originY, int originZ, Set<String> allowedBlocks) {
        if (s == null || s.blocks() == null || s.blocks().isEmpty()) return new Targets(false, List.of(), "schematic_has_no_non_air_blocks");
        if (allowedBlocks == null || allowedBlocks.isEmpty()) return new Targets(false, List.of(), "no_allowed_blocks");
        if (s.blocks().size() > 4096) return new Targets(false, List.of(), "too_many_targets");
        List<BuildPlanner.Target> out = new ArrayList<>();
        for (Entry e : s.blocks()) {
            if (!allowedBlocks.contains(e.blockId())) return new Targets(false, List.of(), "unsupported_block:" + e.blockId());
            out.add(new BuildPlanner.Target(originX + e.x(), originY + e.y(), originZ + e.z(), e.blockId(), e.y()));
        }
        return new Targets(true, List.copyOf(out), "converted_sponge_schematic");
    }

    private static int number(Object o) { return o instanceof Number n ? n.intValue() : -1; }

    private static int readVarInt(byte[] data, int[] cursor) {
        int value = 0, shift = 0;
        while (true) {
            if (cursor[0] >= data.length || shift > 28) return -1;
            int b = data[cursor[0]++] & 0xff;
            value |= (b & 0x7f) << shift;
            if ((b & 0x80) == 0) return value;
            shift += 7;
        }
    }

    private static String readString(DataInputStream in) throws IOException {
        int n = in.readUnsignedShort();
        if (n > 32767) throw new IOException("string too long");
        byte[] b = in.readNBytes(n);
        if (b.length != n) throw new IOException("truncated string");
        return new String(b, StandardCharsets.UTF_8);
    }
    private static Object readPayload(DataInputStream in, int type, int depth) throws IOException {
        if (depth > 48) throw new IOException("nbt too deep");
        return switch (type) {
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> { int n = boundedLength(in.readInt(), MAX_FILE_BYTES); byte[] b = in.readNBytes(n); if (b.length != n) throw new IOException("truncated byte array"); yield b; }
            case 8 -> readString(in);
            case 9 -> {
                int elemType = in.readUnsignedByte(); int n = boundedLength(in.readInt(), MAX_VOLUME);
                List<Object> list = new ArrayList<>(Math.min(n, 4096));
                for (int i = 0; i < n; i++) list.add(readPayload(in, elemType, depth + 1));
                yield list;
            }
            case 10 -> {
                Map<String, Object> map = new LinkedHashMap<>();
                while (true) {
                    int t = in.readUnsignedByte(); if (t == 0) break;
                    String name = readString(in);
                    if (map.size() > 4096) throw new IOException("too many compound entries");
                    map.put(name, readPayload(in, t, depth + 1));
                }
                yield map;
            }
            case 11 -> { int n = boundedLength(in.readInt(), 1_000_000); int[] a = new int[n]; for (int i = 0; i < n; i++) a[i] = in.readInt(); yield a; }
            case 12 -> { int n = boundedLength(in.readInt(), 1_000_000); long[] a = new long[n]; for (int i = 0; i < n; i++) a[i] = in.readLong(); yield a; }
            default -> throw new IOException("unsupported tag type " + type);
        };
    }
    private static int boundedLength(int n, int max) throws IOException { if (n < 0 || n > max) throw new IOException("length out of bounds"); return n; }
}
