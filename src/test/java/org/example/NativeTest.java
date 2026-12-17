package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NativeTest {
    private final String path = System.getProperty("example.library");

    interface ExampleLibrary {
        double calculate(int a, double b, float c);

        long identity64(long value);

        float half(float value);

        @NativeName("store_value")
        void storeValue(int value);

        @NativeName("read_value")
        int readValue();
    }

    interface StandardLibrary {
        @NativeName("abs")
        int absoluteValue(int value);

        int getpid();
    }

    @Test
    void callsFunctionsByNameWithDifferentNumericTypes() {
        var library = Native.load(path, ExampleLibrary.class);

        assertEquals(16.0, library.calculate(2, 3.5, 4.0f));
        assertEquals(5_000_000_000L, library.identity64(5_000_000_000L));
        assertEquals(-1.25f, library.half(-2.5f));
    }

    @Test
    void storesAndReadsValuesUsingNativeNames() {
        var library = Native.load(path, ExampleLibrary.class);

        library.storeValue(-42);
        assertEquals(-42, library.readValue());
        library.storeValue(17);
        assertEquals(17, library.readValue());
    }

    @Test
    void callsSystemAndExampleLibrariesInTurn() {
        String libc = System.getProperty("os.name").startsWith("Mac")
                ? "/usr/lib/libSystem.B.dylib" : "libc.so.6";
        var standard = Native.load(libc, StandardLibrary.class);
        var example = Native.load(path, ExampleLibrary.class);

        assertEquals(42, standard.absoluteValue(-42));
        assertEquals(1.5f, example.half(3.0f));
        assertEquals(ProcessHandle.current().pid(), standard.getpid());
        assertEquals(4.0f, example.half(8.0f));
    }

    @Test
    void reportsMissingLibrary() {
        String missing = path + ".missing";
        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(missing, ExampleLibrary.class));
        assertTrue(error.getMessage().contains(missing));
    }

    @Test
    void reportsMissingFunctionDuringLoading() {
        interface MissingFunction {
            @NativeName("missing_function")
            int missing();
        }

        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(path, MissingFunction.class));
        assertTrue(error.getMessage().contains("missing_function"));
        assertTrue(error.getMessage().contains(path));
    }

    @Test
    void rejectsUnsupportedArgumentType() {
        interface InvalidArgument {
            float half(short value);
        }

        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(path, InvalidArgument.class));
        assertTrue(error.getMessage().contains("short"));
        assertTrue(error.getMessage().contains("half"));
    }

    @Test
    void rejectsUnsupportedReturnType() {
        interface InvalidResult {
            boolean read_value();
        }

        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(path, InvalidResult.class));
        assertTrue(error.getMessage().contains("boolean"));
        assertTrue(error.getMessage().contains("read_value"));
    }
}
