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

import static java.lang.foreign.ValueLayout.*;

public final class Native {
    private static final Map<Class<?>, ValueLayout> LAYOUTS = Map.of(
            int.class, JAVA_INT,
            long.class, JAVA_LONG,
            float.class, JAVA_FLOAT,
            double.class, JAVA_DOUBLE
    );

    private Native() {
    }

    public static <T> T load(String libraryName, Class<T> libraryInterface) {
        if (!libraryInterface.isInterface()) {
            throw new IllegalArgumentException("Ожидался интерфейс, получен " + libraryInterface.getName());
        }

        var library = openLibrary(libraryName);
        var functions = new HashMap<Method, MethodHandle>();
        for (Method method : libraryInterface.getMethods()) {
            if (Modifier.isAbstract(method.getModifiers())) {
                functions.put(method, bind(library, libraryName, method));
            }
        }

        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> libraryInterface.getName() + " [" + libraryName + "]";
                    default -> throw new UnsupportedOperationException(method.toString());
                };
            }
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            return functions.get(method).invokeWithArguments(args);
        };
        return libraryInterface.cast(Proxy.newProxyInstance(
                libraryInterface.getClassLoader(), new Class<?>[]{libraryInterface}, handler));
    }

    private static SymbolLookup openLibrary(String libraryName) {
        try {
            return SymbolLookup.libraryLookup(libraryName, Arena.ofAuto());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Не удалось загрузить библиотеку " + libraryName, e);
        }
    }

    private static MethodHandle bind(SymbolLookup library, String libraryName, Method method) {
        var signature = descriptor(method);
        var annotation = method.getAnnotation(NativeName.class);
        String name = annotation == null ? method.getName() : annotation.value();
        var address = library.find(name).orElseThrow(() -> new IllegalArgumentException(
                "В библиотеке " + libraryName + " не найдена функция " + name + " для метода " + method));
        return Linker.nativeLinker().downcallHandle(address, signature);
    }

    private static FunctionDescriptor descriptor(Method method) {
        Class<?>[] types = method.getParameterTypes();
        var arguments = new ValueLayout[types.length];
        for (int i = 0; i < types.length; i++) {
            arguments[i] = layout(types[i], method);
        }
        if (method.getReturnType() == void.class) {
            return FunctionDescriptor.ofVoid(arguments);
        }
        return FunctionDescriptor.of(layout(method.getReturnType(), method), arguments);
    }

    private static ValueLayout layout(Class<?> type, Method method) {
        var layout = LAYOUTS.get(type);
        if (layout == null) {
            throw new IllegalArgumentException("Неподдерживаемый тип " + type.getTypeName() + " в методе " + method);
        }
        return layout;
    }
}
