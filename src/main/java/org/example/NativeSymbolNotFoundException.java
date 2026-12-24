package org.example;

public class NativeSymbolNotFoundException extends RuntimeException {

        private final String symbolName;
        private final String libraryName;

        public NativeSymbolNotFoundException(String symbolName) {
            super("Native symbol not found: '" + symbolName + "'");
            this.symbolName = symbolName;
            this.libraryName = null;
        }

        public NativeSymbolNotFoundException(String symbolName, String libraryName) {
            super("Native symbol '" + symbolName + "' not found in library '" + libraryName + "'");
            this.symbolName = symbolName;
            this.libraryName = libraryName;
        }

        public NativeSymbolNotFoundException(String symbolName, String libraryName, Throwable cause) {
            super("Native symbol '" + symbolName + "' not found in library '" + libraryName + "'", cause);
            this.symbolName = symbolName;
            this.libraryName = libraryName;
        }

        public String getSymbolName() {
            return symbolName;
        }

        public String getLibraryName() {
            return libraryName;
        }
}