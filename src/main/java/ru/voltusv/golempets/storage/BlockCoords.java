package ru.voltusv.golempets.storage;

/**
 * Целочисленные координаты блока в мире
 *
 * @param x координата по оси X
 * @param y координата по оси Y
 * @param z координата по оси Z
 */
public record BlockCoords(int x, int y, int z) {}
