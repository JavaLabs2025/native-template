package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExceptionTest {

    // --- Вспомогательные интерфейсы ---

    interface NonExistentSymbolLibrary {
        int noSuchFunction(int x);
    }

    interface UnsupportedReturnTypeLibrary {
        Object calculate(int a, double b, float c); // имя calculate существует
    }

    interface UnsupportedParamTypeLibrary {
        void calculate(Object a, double b, float c); // имя calculate существует
    }

    interface EmptyNativeNameLibrary {
        @NativeName("")
        int emptyName();
    }

    interface StringLibrary {
        @NativeName("ascii_length")
        long length(String text);
    }

    interface GoodLibrary {
        int abs(int value);
    }

    // --- 1. Библиотека отсутствует или не загружается ---

    @Test
    void loadingMissingLibraryThrows() {
        assertThrows(RuntimeException.class, () ->
                Native.load("libdoes_not_exist_12345.so", GoodLibrary.class));
    }

    // --- 2. Символ не найден ---

    @Test
    void missingSymbolThrowsNativeSymbolNotFoundException() {
        String lib = System.getProperty("example.library");
        NativeSymbolNotFoundException ex = assertThrows(
                NativeSymbolNotFoundException.class,
                () -> Native.load(lib, NonExistentSymbolLibrary.class));
        assertTrue(ex.getMessage().contains("noSuchFunction"),
                "Message should mention the missing symbol: " + ex.getMessage());
    }

    // --- 3. Неподдерживаемые типы ---

    @Test
    void unsupportedReturnTypeThrows() {
        String lib = System.getProperty("example.library");
        assertThrows(UnsupportedTypeException.class, () ->
                Native.load(lib, UnsupportedReturnTypeLibrary.class));
    }

    @Test
    void unsupportedParameterTypeThrows() {
        String lib = System.getProperty("example.library");
        assertThrows(UnsupportedTypeException.class, () ->
                Native.load(lib, UnsupportedParamTypeLibrary.class));
    }

    // --- 4. Не интерфейс ---

    @Test
    void nonInterfaceClassThrows() {
        String lib = System.getProperty("example.library");
        assertThrows(IllegalArgumentException.class, () ->
                Native.load(lib, GoodLibrary.class.getClass())); // Class<?> — не интерфейс
    }

    // --- 5. Пустое значение @NativeName ---

    @Test
    void emptyNativeNameThrows() {
        String lib = System.getProperty("example.library");
        assertThrows(IllegalArgumentException.class, () ->
                Native.load(lib, EmptyNativeNameLibrary.class));
    }

    // --- 6. Строки: не-ASCII и NUL ---

    @Test
    void nonAsciiStringThrows() {
        String lib = System.getProperty("example.library");
        StringLibrary sl = Native.load(lib, StringLibrary.class);
        assertThrows(IllegalArgumentException.class, () -> sl.length("Привет"));
    }

    @Test
    void nulInStringThrows() {
        String lib = System.getProperty("example.library");
        StringLibrary sl = Native.load(lib, StringLibrary.class);
        assertThrows(IllegalArgumentException.class, () -> sl.length("Hel\0lo"));
    }

    // --- 7. Проверка, что корректные вызовы не бросают ---

    @Test
    void validCallDoesNotThrow() {
        String lib = System.getProperty("example.library");
        StringLibrary sl = Native.load(lib, StringLibrary.class);
        assertEquals(5L, sl.length("Hello"));
        assertEquals(0L, sl.length(""));
    }
}