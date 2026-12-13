package com.Mihael.saferoute;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Elevation in metres from SRTM ".hgt" tiles (one file per 1 x 1 degree square, named like N46E023.hgt).
 * Each file is a square grid of big-endian 16-bit integers, north row first; -32768 means "no data".
 */
public final class ElevationModel {

    private static final short VOID = -32768;
    private static final Pattern TILE_NAME = Pattern.compile("([NS])(\\d{2})([EW])(\\d{3})\\.hgt", Pattern.CASE_INSENSITIVE);

    private record Tile(int size, short[] samples) {
    }

    private final Map<Long, Tile> tiles = new HashMap<>();

    public static ElevationModel empty() {
        return new ElevationModel();
    }

    /** Reads every .hgt file in the folder. */
    public static ElevationModel load(Path directory) throws IOException {
        ElevationModel model = new ElevationModel();
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                Matcher name = TILE_NAME.matcher(file.getFileName().toString());
                if (!name.matches()) {
                    continue;
                }
                int lat = Integer.parseInt(name.group(2)) * (name.group(1).equalsIgnoreCase("S") ? -1 : 1);
                int lon = Integer.parseInt(name.group(4)) * (name.group(3).equalsIgnoreCase("W") ? -1 : 1);
                model.tiles.put(key(lat, lon), readTile(file));
            }
        }
        return model;
    }

    private static Tile readTile(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        int size = (int) Math.round(Math.sqrt(bytes.length / 2.0));
        if (size < 2 || (long) size * size * 2 != bytes.length) {
            throw new IOException(file.getFileName() + " is not a square elevation grid (" + bytes.length + " bytes)");
        }
        short[] samples = new short[size * size];
        ByteBuffer.wrap(bytes).asShortBuffer().get(samples);
        return new Tile(size, samples);
    }

    private static long key(int lat, int lon) {
        return ((long) lat << 32) ^ (lon & 0xffffffffL);
    }

    public boolean isEmpty() {
        return tiles.isEmpty();
    }

    public int tileCount() {
        return tiles.size();
    }

    /** Elevation in metres at a point, or NaN when no tile covers it or the tile has no data there. */
    public double elevationAt(double lat, double lon) {
        int tileLat = (int) Math.floor(lat);
        int tileLon = (int) Math.floor(lon);
        Tile tile = tiles.get(key(tileLat, tileLon));
        if (tile == null) {
            return Double.NaN;
        }
        int last = tile.size() - 1;
        double y = (tileLat + 1 - lat) * last;     // row 0 is the northern edge
        double x = (lon - tileLon) * last;
        int row = Math.min(last - 1, Math.max(0, (int) Math.floor(y)));
        int col = Math.min(last - 1, Math.max(0, (int) Math.floor(x)));
        double fy = Math.min(1, Math.max(0, y - row));
        double fx = Math.min(1, Math.max(0, x - col));

        double topLeft = sample(tile, row, col);
        double topRight = sample(tile, row, col + 1);
        double bottomLeft = sample(tile, row + 1, col);
        double bottomRight = sample(tile, row + 1, col + 1);

        double[] values = {topLeft, topRight, bottomLeft, bottomRight};
        double[] weights = {(1 - fy) * (1 - fx), (1 - fy) * fx, fy * (1 - fx), fy * fx};
        double sum = 0;
        double weightSum = 0;
        for (int i = 0; i < 4; i++) {
            if (!Double.isNaN(values[i])) {     // a missing corner is skipped, the others share its weight
                sum += values[i] * weights[i];
                weightSum += weights[i];
            }
        }
        if (weightSum > 1e-9) {
            return sum / weightSum;
        }
        // the point sits exactly on a missing sample: use the plain average of the neighbours that do have data
        double total = 0;
        int known = 0;
        for (double value : values) {
            if (!Double.isNaN(value)) {
                total += value;
                known++;
            }
        }
        return known == 0 ? Double.NaN : total / known;
    }

    private static double sample(Tile tile, int row, int col) {
        short value = tile.samples()[row * tile.size() + col];
        return value == VOID ? Double.NaN : value;
    }
}
