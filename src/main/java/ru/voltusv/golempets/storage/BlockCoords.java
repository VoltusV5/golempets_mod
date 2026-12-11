package ru.voltusv.golempets.storage;

/**
 * Иммутабельные целочисленные координаты блока в мире, независимые от {@code net.minecraft.*}.
 *
 * @param x координата по оси X
 * @param y координата по оси Y
 * @param z координата по оси Z
 */
public record BlockCoords(int x, int y, int z) {
}
