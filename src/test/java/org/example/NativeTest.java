package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NativeTest {
    private static final String EXAMPLE = System.getProperty("example.library");

    interface Example {
        double calculate(int a, double b, float c);
        long identity64(long value);
        float half(float value);

        @NativeName("store_value")
        void store(int value);

        @NativeName("read_value")
        int read();

        @NativeName("ascii_length")
        long length(String text);
    }

    interface StandardLibrary {
        @NativeName("abs")
        int absoluteValue(int value);

        int strcmp(String first, String second);
    }

    private static String standardLibraryName() {
        String os = System.getProperty("os.name");
        if (os.startsWith("Windows")) return "msvcrt.dll";
        if (os.startsWith("Mac")) return "/usr/lib/libSystem.B.dylib";
        return "libc.so.6";
    }

    @Test
    void callsTwoLibrariesRepeatedly() {
        Example example = Native.load(EXAMPLE, Example.class);
        StandardLibrary libc = Native.load(standardLibraryName(), StandardLibrary.class);

        assertEquals(42, libc.absoluteValue(-42));
        assertEquals(16.0, example.calculate(2, 3.5, 4.0f));
        assertEquals(7, libc.absoluteValue(7));
        assertEquals(-3.0, example.calculate(1, 2.0, -2.0f));
    }

    @Test
    void preservesLongAndFloatValues() {
        Example example = Native.load(EXAMPLE, Example.class);
        assertEquals(5_000_000_000L, example.identity64(5_000_000_000L));
        assertEquals(-1.25f, example.half(-2.5f));
    }

    @Test
    void callsVoidFunctionAndReadsValueWithoutArguments() {
        Example example = Native.load(EXAMPLE, Example.class);
        example.store(123);
        assertEquals(123, example.read());
        example.store(-7);
        assertEquals(-7, example.read());
    }

    @Test
    void passesAsciiStrings() {
        Example example = Native.load(EXAMPLE, Example.class);
        assertEquals(5L, example.length("Hello"));
        assertEquals(0L, example.length(""));
    }

    @Test
    void passesTwoStringsInOneCall() {
        StandardLibrary libc = Native.load(standardLibraryName(), StandardLibrary.class);
        assertEquals(0, libc.strcmp("same", "same"));
        assertTrue(libc.strcmp("abc", "abd") < 0);
    }

    @Test
    void rejectsInvalidStrings() {
        Example example = Native.load(EXAMPLE, Example.class);
        assertThrows(IllegalArgumentException.class, () -> example.length("a\0b"));
        assertThrows(IllegalArgumentException.class, () -> example.length("Привет"));
        assertThrows(IllegalArgumentException.class, () -> example.length(null));
    }

    @Test
    void reportsMissingLibrary() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> Native.load("missing_library_123", Example.class));
        assertTrue(error.getMessage().contains("missing_library_123"));
    }

    @Test
    void reportsMissingFunctionAtLoadTime() {
        interface MissingFunction {
            int missing_function();
        }

        var error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(EXAMPLE, MissingFunction.class));
        assertTrue(error.getMessage().contains("missing_function"));
    }

    @Test
    void rejectsUnsupportedParameter() {
        interface InvalidParameter {
            float half(boolean value);
        }

        var error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(EXAMPLE, InvalidParameter.class));
        assertTrue(error.getMessage().contains("boolean"));
    }

    @Test
    void rejectsStringResult() {
        interface InvalidResult {
            String read_value();
        }

        var error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(EXAMPLE, InvalidResult.class));
        assertTrue(error.getMessage().contains("String"));
    }

    @Test
    void rejectsClassInsteadOfInterface() {
        assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, Main.class));
    }
}
