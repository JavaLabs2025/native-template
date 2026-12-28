package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public final class Native {
    private Native() {
    }

    public static <T> T load(String libraryName, Class<T> type) {
        if (!type.isInterface()) {
            throw new IllegalArgumentException("Expected interface, got: " + type.getName());
        }

        SymbolLookup library = SymbolLookup.libraryLookup(libraryName, Arena.ofAuto());
        Map<Method, MethodHandle> functions = new HashMap<>();
        for (Method method : type.getMethods()) {
            if (Modifier.isAbstract(method.getModifiers())) {
                functions.put(method, bind(library, method));
            }
        }

        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "toString" -> type.getName() + " (" + libraryName + ")";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                };
            }
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            return invoke(functions.get(method), args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static MethodHandle bind(SymbolLookup library, Method method) {
        NativeName annotation = method.getAnnotation(NativeName.class);
        String name = annotation == null ? method.getName() : annotation.value();
        FunctionDescriptor signature = signature(method);
        var address = library.find(name)
                .orElseThrow(() -> new IllegalArgumentException("No native function found: " + name));
        return Linker.nativeLinker().downcallHandle(address, signature);
    }

    private static FunctionDescriptor signature(Method method) {
        Class<?>[] types = method.getParameterTypes();
        ValueLayout[] parameters = new ValueLayout[types.length];
        for (int i = 0; i < types.length; i++) {
            parameters[i] = types[i] == String.class ? ValueLayout.ADDRESS : layout(types[i]);
        }
        if (method.getReturnType() == void.class) {
            return FunctionDescriptor.ofVoid(parameters);
        }
        return FunctionDescriptor.of(layout(method.getReturnType()), parameters);
    }

    private static ValueLayout layout(Class<?> type) {
        if (type == int.class) return ValueLayout.JAVA_INT;
        if (type == long.class) return ValueLayout.JAVA_LONG;
        if (type == float.class) return ValueLayout.JAVA_FLOAT;
        if (type == double.class) return ValueLayout.JAVA_DOUBLE;
        throw new IllegalArgumentException("unsupported type: " + type.getTypeName());
    }

    private static Object invoke(MethodHandle function, Object[] args) throws Throwable {
        if (args == null) {
            return function.invokeWithArguments();
        }
        try (Arena arena = Arena.ofConfined()) {
            for (int i = 0; i < args.length; i++) {
                if (args[i] == null) {
                    throw new IllegalArgumentException("string cannot be null");
                }
                if (args[i] instanceof String text) {
                    checkAscii(text);
                    args[i] = arena.allocateFrom(text);
                }
            }
            return function.invokeWithArguments(args);
        }
    }

    private static void checkAscii(String text) {
        for (int i = 0; i < text.length(); i++) {
            char symbol = text.charAt(i);
            if (symbol == 0 || symbol > 127) {
                throw new IllegalArgumentException("Gve ASCII string no empty symbols");
            }
        }
    }
}
