package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;

import static java.lang.foreign.ValueLayout.*;

record NativeFunction(MethodHandle handle, Class<?>[] parameters, boolean hasStrings) {
    static NativeFunction bind(SymbolLookup lookup, String library, Method method) {
        NativeName annotation = method.getAnnotation(NativeName.class);
        String name = annotation == null ? method.getName() : annotation.value();
        if (name.isBlank() || name.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Invalid native name for " + method);
        }

        Class<?>[] parameters = method.getParameterTypes();
        MemoryLayout[] layouts = new MemoryLayout[parameters.length];
        boolean hasStrings = false;
        for (int i = 0; i < parameters.length; i++) {
            if (parameters[i] == String.class) {
                layouts[i] = ADDRESS;
                hasStrings = true;
            } else {
                layouts[i] = numericLayout(parameters[i], method);
            }
        }
        Class<?> result = method.getReturnType();
        FunctionDescriptor descriptor = result == void.class
                ? FunctionDescriptor.ofVoid(layouts)
                : FunctionDescriptor.of(numericLayout(result, method), layouts);
        var address = lookup.find(name).orElseThrow(() ->
                new IllegalArgumentException("Missing symbol '" + name + "' in " + library + " for " + method));
        var handle = Linker.nativeLinker().downcallHandle(address, descriptor);
        return new NativeFunction(handle, parameters, hasStrings);
    }

    private static MemoryLayout numericLayout(Class<?> type, Method method) {
        if (type == int.class) return JAVA_INT;
        if (type == long.class) return JAVA_LONG;
        if (type == float.class) return JAVA_FLOAT;
        if (type == double.class) return JAVA_DOUBLE;
        throw new IllegalArgumentException("Unsupported type " + type.getTypeName() + " in " + method);
    }

    Object invoke(Object[] args) throws Throwable {
        if (!hasStrings) {
            return handle.invokeWithArguments(args);
        }
        try (Arena arena = Arena.ofConfined()) {
            for (int i = 0; i < parameters.length; i++) {
                if (parameters[i] == String.class) {
                    String text = (String) args[i];
                    if (text == null || text.chars().anyMatch(c -> c == 0 || c > 127)) {
                        throw new IllegalArgumentException("Argument " + (i + 1) + " must be non-null ASCII without NUL");
                    }
                    args[i] = arena.allocateFrom(text);
                }
            }
            return handle.invokeWithArguments(args);
        }
    }
}
