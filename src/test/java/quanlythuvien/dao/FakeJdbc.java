package quanlythuvien.dao;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Minimal JDBC double built on {@link Proxy}.
 * <p>
 * Mockito's inline mock maker cannot instrument the JDK {@code java.sql}
 * interfaces on the JDK used by the build, so DAO tests record calls with this
 * helper instead of mocking {@code Connection}/{@code PreparedStatement}.
 * </p>
 */
public final class FakeJdbc implements InvocationHandler {

    private final Map<String, List<Object[]>> calls = new HashMap<>();
    private final Map<String, Function<Object[], Object>> handlers = new HashMap<>();
    private final Map<String, Throwable> failures = new HashMap<>();

    public static FakeJdbc create() {
        return new FakeJdbc();
    }

    /**
     * Builds a proxy implementing the given interface and recording every call.
     *
     * @param type interface to implement
     * @param <T>  interface type
     * @return proxy instance
     */
    public <T> T proxy(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, this));
    }

    /**
     * Registers a handler for one method name.
     *
     * @param method  method name
     * @param handler maps arguments to the return value
     * @return this recorder
     */
    public FakeJdbc on(String method, Function<Object[], Object> handler) {
        handlers.put(method, handler);
        return this;
    }

    /**
     * Makes a method always return the given value.
     *
     * @param method method name
     * @param value  return value
     * @return this recorder
     */
    public FakeJdbc result(String method, Object value) {
        return on(method, args -> value);
    }

    /**
     * Makes a method return the values in order, repeating the last one.
     *
     * @param method method name
     * @param values return values
     * @return this recorder
     */
    public FakeJdbc sequence(String method, Object... values) {
        int[] index = {0};
        return on(method, args -> values[Math.min(index[0]++, values.length - 1)]);
    }

    /**
     * Makes a method throw the given failure.
     *
     * @param method  method name
     * @param failure throwable to raise
     * @return this recorder
     */
    public FakeJdbc failWith(String method, Throwable failure) {
        failures.put(method, failure);
        return this;
    }

    /**
     * @param method method name
     * @return recorded argument arrays, empty when the method was not called
     */
    public List<Object[]> calls(String method) {
        return calls.getOrDefault(method, List.of());
    }

    /**
     * @param method method name
     * @return number of calls
     */
    public int count(String method) {
        return calls(method).size();
    }

    /**
     * @param method method name
     * @return first argument of the first call, or {@code null}
     */
    public Object firstArgument(String method) {
        List<Object[]> recorded = calls(method);
        if (recorded.isEmpty() || recorded.get(0).length == 0) {
            return null;
        }
        return recorded.get(0)[0];
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] arguments) throws Throwable {
        String name = method.getName();
        if ("toString".equals(name)) {
            return "FakeJdbc";
        }
        if ("hashCode".equals(name)) {
            return System.identityHashCode(proxy);
        }
        if ("equals".equals(name)) {
            return proxy == arguments[0];
        }
        Object[] recordedArguments = arguments == null ? new Object[0] : arguments;
        calls.computeIfAbsent(name, key -> new ArrayList<>()).add(recordedArguments);
        Throwable failure = failures.get(name);
        if (failure != null) {
            throw failure;
        }
        Function<Object[], Object> handler = handlers.get(name);
        if (handler != null) {
            return handler.apply(recordedArguments);
        }
        return defaultValue(method.getReturnType());
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == double.class) {
            return 0.0d;
        }
        if (type == float.class) {
            return 0.0f;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }
}
