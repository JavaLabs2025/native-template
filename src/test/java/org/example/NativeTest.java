package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NativeTest {
    private static final String EXAMPLE = System.getProperty("example.library");

    public interface Example {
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

    public interface Standard {
        @NativeName("abs")
        int absolute(int value);

        int strcmp(String first, String second);

        default int distance(int x, int y) {
            return absolute(x - y);
        }
    }

    private interface Missing {
        int unknown_function();
    }

    private interface InvalidArgument {
        float half(boolean value);
    }

    private interface InvalidResult {
        @NativeName("read_value")
        String read();
    }

    @Test
    void mapsNumericTypes() {
        Example example = Native.load(EXAMPLE, Example.class);
        assertEquals(16.0, example.calculate(2, 3.5, 4.0f));
        assertEquals(5_000_000_000L, example.identity64(5_000_000_000L));
        assertEquals(Long.MIN_VALUE, example.identity64(Long.MIN_VALUE));
        assertEquals(-1.25f, example.half(-2.5f));
    }

    @Test
    void callsTwoLibrariesRepeatedly() {
        String os = System.getProperty("os.name");
        String libc = os.startsWith("Mac") ? "/usr/lib/libSystem.B.dylib"
                : os.startsWith("Windows") ? "msvcrt.dll" : "libc.so.6";
        Standard standard = Native.load(libc, Standard.class);
        Example example = Native.load(EXAMPLE, Example.class);
        for (int value : new int[]{-42, 0, 123}) {
            example.store(value);
            assertEquals(Math.abs(value), standard.absolute(value));
            assertEquals(value, example.read());
        }
        assertEquals(4, standard.distance(1, 5));
        assertTrue(standard.strcmp("ab", "abc") < 0);
        assertEquals(0, standard.strcmp("abc", "abc"));
    }

    @Test
    void handlesAsciiAndRejectsInvalidStrings() {
        Example example = Native.load(EXAMPLE, Example.class);
        assertEquals(5L, example.length("Hello"));
        assertEquals(0L, example.length(""));
        assertThrows(IllegalArgumentException.class, () -> example.length("a\0b"));
        assertThrows(IllegalArgumentException.class, () -> example.length("Привет"));
        assertThrows(IllegalArgumentException.class, () -> example.length(null));
    }

    @Test
    void rejectsMissingLibraryAndSymbolDuringLoad() {
        var library = assertThrows(IllegalArgumentException.class,
                () -> Native.load(EXAMPLE + ".missing", Example.class));
        assertTrue(library.getMessage().contains(".missing"));
        var symbol = assertThrows(IllegalArgumentException.class,
                () -> Native.load(EXAMPLE, Missing.class));
        assertTrue(symbol.getMessage().contains("unknown_function"));
    }

    @Test
    void rejectsInvalidSignaturesDuringLoad() {
        assertThrows(IllegalArgumentException.class, () -> Native.load(EXAMPLE, String.class));
        var parameter = assertThrows(IllegalArgumentException.class,
                () -> Native.load(EXAMPLE, InvalidArgument.class));
        assertTrue(parameter.getMessage().contains("boolean"));
        var result = assertThrows(IllegalArgumentException.class,
                () -> Native.load(EXAMPLE, InvalidResult.class));
        assertTrue(result.getMessage().contains("java.lang.String"));
    }

    @Test
    void handlesObjectMethodsLocally() {
        Example first = Native.load(EXAMPLE, Example.class);
        Example second = Native.load(EXAMPLE, Example.class);
        assertEquals(first, first);
        assertNotEquals(first, second);
        assertEquals(System.identityHashCode(first), first.hashCode());
        assertTrue(first.toString().contains(EXAMPLE));
    }
}
