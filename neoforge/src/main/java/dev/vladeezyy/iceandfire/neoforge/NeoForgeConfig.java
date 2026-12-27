package dev.vladeezyy.iceandfire.neoforge;

import dev.vladeezyy.iceandfire.platform.ConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;

/** A ModConfigSpec built from a common {@link ConfigSpec}, its values bound to it (the same TOML files as before) */
final class NeoForgeConfig {
    private NeoForgeConfig() {}

    static ModConfigSpec build(ConfigSpec spec) {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        for (ConfigSpec.ConfigValue<?> value : spec.values()) {
            if (!value.comment().isEmpty()) {
                builder.comment(value.comment().toArray(String[]::new));
            }
            builder.translation(value.path().getLast());
            if (value instanceof ConfigSpec.BooleanValue bool) {
                bind(bool, builder.define(value.path(), (boolean) bool.defaultValue()));
            } else if (value instanceof ConfigSpec.IntValue integer) {
                bind(integer, builder.defineInRange(value.path(), (int) integer.defaultValue(), integer.min(), integer.max()));
            } else if (value instanceof ConfigSpec.DoubleValue number) {
                bind(number, builder.defineInRange(value.path(), (double) number.defaultValue(), number.min(), number.max()));
            }
        }
        ModConfigSpec built = builder.build();
        spec.onSave(built::save);
        return built;
    }

    private static <T> void bind(ConfigSpec.ConfigValue<T> value, ModConfigSpec.ConfigValue<T> bound) {
        value.bind(bound, bound::set);
    }
}
