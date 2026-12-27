package com.kragnoth.creativeengineering.gametest;

import com.kragnoth.creativeengineering.CreativeEngineering;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Registers the {@link GameTest} methods of a class: each test class calls both methods from its own event subscribers, so
 * the groups (base, guns, suits) don't know of each other. Test ids are what 1.21.1 called them: class.method, lower case.
 */
public final class Playtests {
    private Playtests() {}

    public static void functions(RegisterEvent event, Class<?> tests) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            for (Method m : methods(tests)) {
                registry.register(id(m), h -> run(m, h));
            }
        });
    }

    public static void instances(RegisterGameTestsEvent event, Class<?> tests) {
        // One batch per environment. An unregistered empty one equals every other, so all groups share a batch, as in 1.21.1.
        Holder<TestEnvironmentDefinition<?>> environment = Holder.direct(new TestEnvironmentDefinition.AllOf(List.of()));
        for (Method m : methods(tests)) {
            GameTest test = m.getAnnotation(GameTest.class);
            event.registerTest(id(m), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id(m)),
                    new TestData<>(environment, CreativeEngineering.id(test.template()), test.timeoutTicks(), 0, true)));
        }
    }

    static ResourceKey<Recipe<?>> recipe(String path) {
        return recipe(CreativeEngineering.id(path));
    }

    public static ResourceKey<Recipe<?>> recipe(Identifier id) {
        return ResourceKey.create(Registries.RECIPE, id);
    }

    private static List<Method> methods(Class<?> tests) {
        return Arrays.stream(tests.getDeclaredMethods()).filter(m -> m.isAnnotationPresent(GameTest.class))
                .sorted(Comparator.comparing(Method::getName)).toList();
    }

    /** Named under the mod whose subscriber the class is, so each mod's tests can be run alone. */
    private static Identifier id(Method m) {
        String mod = m.getDeclaringClass().getAnnotation(EventBusSubscriber.class).modid();
        return Identifier.fromNamespaceAndPath(mod, (m.getDeclaringClass().getSimpleName() + "." + m.getName()).toLowerCase(Locale.ROOT));
    }

    private static void run(Method m, GameTestHelper h) {
        try {
            m.invoke(null, new PlaytestHelper(h.testInfo));
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException failure) {
                throw failure;
            }
            throw new RuntimeException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }
}
