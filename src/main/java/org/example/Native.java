package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public final class Native {
    private Native() {
    }

    public static <T> T load(String library, Class<T> type) {
        if (type == null || !type.isInterface() || type.isSealed()) {
            throw new IllegalArgumentException("Expected a non-sealed interface: " + type);
        }
        if (library == null || library.isBlank() || library.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Invalid library name: " + library);
        }

        SymbolLookup lookup;
        try {
            lookup = SymbolLookup.libraryLookup(library, Arena.ofAuto());
        } catch (IllegalArgumentException | UnsatisfiedLinkError e) {
            throw new IllegalArgumentException("Cannot load native library: " + library, e);
        }

        Map<Method, NativeFunction> functions = new HashMap<>();
        for (Method method : type.getMethods()) {
            if (Modifier.isAbstract(method.getModifiers()) && !isObjectMethod(method)) {
                functions.put(method, NativeFunction.bind(lookup, library, method));
            }
        }

        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> type.getName() + "[" + library + "]";
                    default -> throw new AssertionError(method);
                };
            }
            if (method.isDefault()) {
                if (method.canAccess(proxy)) {
                    return InvocationHandler.invokeDefault(proxy, method, args);
                }
                Class<?> owner = method.getDeclaringClass();
                return MethodHandles.privateLookupIn(owner, MethodHandles.lookup())
                        .unreflectSpecial(method, owner).bindTo(proxy).invokeWithArguments(args);
            }
            return functions.get(method).invoke(args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static boolean isObjectMethod(Method method) {
        return switch (method.getName()) {
            case "equals" -> method.getParameterCount() == 1 && method.getParameterTypes()[0] == Object.class;
            case "hashCode", "toString" -> method.getParameterCount() == 0;
            default -> false;
        };
    }
}
