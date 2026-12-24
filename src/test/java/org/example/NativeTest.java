package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class NativeTest {
    public interface ExampleLibrary {
        double calculate(int a, double b, float c);
        long identity64(long value);
        float half(float value);
        long ascii_length(String text);
        void store_value(int value);
        int read_value();
    }

    private static ExampleLibrary load() {
        return Native.load(System.getProperty("example.library"), ExampleLibrary.class);
    }

    @Test
    void calculateHandlesMixedArguments() {
        ExampleLibrary lib = load();
        assertEquals(16.0, lib.calculate(2, 3.5, 4.0f), 1e-9);
    }

    @Test
    void identity64PreservesLongBeyondIntRange() {
        ExampleLibrary lib = load();
        long value = 5_000_000_000L;
        assertEquals(value, lib.identity64(value));
    }

    @Test
    void halfHandlesFloatArgumentAndResult() {
        ExampleLibrary lib = load();
        assertEquals(-1.25f, lib.half(-2.5f), 1e-6f);
    }

    @Test
    void storeAndReadValueRoundTrip() {
        ExampleLibrary lib = load();
        lib.store_value(42);
        assertEquals(42, lib.read_value());
    }

    @Test
    void multipleLibrariesWorkSimultaneously() {
        ExampleLibrary example = Native.load(System.getProperty("example.library"), ExampleLibrary.class);
        MathLibrary math = Native.load("libm.so.6", MathLibrary.class);

        assertEquals(16.0, example.calculate(2, 3.5, 4.0f), 1e-9);
        assertEquals(4.0, math.sqrt(16.0), 1e-9);
        assertEquals(1024.0, math.pow(2, 10), 1e-9);
    }

    public interface MathLibrary {
        double sqrt(double x);
        double pow(double x, double y);
    }

    @Test
    void voidMethodReturnsWithoutResult() {
        ExampleLibrary lib = load();
        // store_value возвращает void — проверяем, что вызов не падает
        assertDoesNotThrow(() -> lib.store_value(7));
    }

    @Test
    void asciiLengthCountsCharacters() {
        ExampleLibrary lib = load();
        assertEquals(5L, lib.ascii_length("Hello"));
        assertEquals(0L, lib.ascii_length(""));
    }

    @Test
    void asciiLengthRejectsNonAscii() {
        ExampleLibrary lib = load();
        assertThrows(IllegalArgumentException.class, () -> lib.ascii_length("Привет"));
    }

    @Test
    void asciiLengthRejectsNulCharacter() {
        ExampleLibrary lib = load();
        assertThrows(IllegalArgumentException.class, () -> lib.ascii_length("Hel\0lo"));
    }
}
