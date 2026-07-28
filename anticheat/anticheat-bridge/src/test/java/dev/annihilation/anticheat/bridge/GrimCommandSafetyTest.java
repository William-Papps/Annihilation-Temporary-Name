package dev.annihilation.anticheat.bridge;

import static org.junit.jupiter.api.Assertions.assertTrue;

import ac.grim.grimac.api.AbstractCheck;
import ac.grim.grimac.api.GrimUser;
import ac.grim.grimac.api.event.events.CommandExecuteEvent;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

class GrimCommandSafetyTest {
    @Test
    void cancelsEveryGrimCommandIncludingArbitraryPunishments() {
        CommandExecuteEvent event = new CommandExecuteEvent(
                proxy(GrimUser.class),
                proxy(AbstractCheck.class),
                "test evidence",
                "kick Player automatic punishment");

        GrimFlagSubscriber.cancelCommand(event);

        assertTrue(event.isCancelled());
    }

    private static <T> T proxy(Class<T> type) {
        Object instance = Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[]{type},
                (ignored, method, arguments) -> defaultValue(method.getReturnType()));
        return type.cast(instance);
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == char.class) {
            return '\0';
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == float.class) {
            return 0.0F;
        }
        return 0.0D;
    }
}
