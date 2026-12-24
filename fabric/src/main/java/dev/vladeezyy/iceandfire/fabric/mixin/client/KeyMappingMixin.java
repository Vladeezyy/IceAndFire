package dev.vladeezyy.iceandfire.fabric.mixin.client;

import com.github.alexthe666.iceandfire.client.IafKeybindRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Before 1.21.9 vanilla gives a key press to one mapping per key, and X is "load toolbar" there: a ridden dragon never
 * went down (NeoForge presses every mapping of the key). A press of a key the mod uses reaches all mappings on it.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Shadow
    @Final
    private static Map<String, KeyMapping> ALL;
    @Shadow
    @Final
    private static Map<InputConstants.Key, KeyMapping> MAP;
    @Shadow
    private InputConstants.Key key;
    @Shadow
    private int clickCount;

    @Unique
    private static boolean iceandfire$isOurs(InputConstants.Key key) {
        return iceandfire$isOn(IafKeybindRegistry.dragon_down, key) || iceandfire$isOn(IafKeybindRegistry.dragon_strike, key)
            || iceandfire$isOn(IafKeybindRegistry.dragon_fireAttack, key) || iceandfire$isOn(IafKeybindRegistry.dragon_change_view, key);
    }

    @Unique
    private static boolean iceandfire$isOn(KeyMapping mapping, InputConstants.Key key) {
        return mapping != null && key.equals(((KeyMappingMixin) (Object) mapping).key);
    }

    @Inject(method = "set", at = @At("TAIL"))
    private static void iceandfire$setAll(InputConstants.Key key, boolean held, CallbackInfo ci) {
        if (key.equals(InputConstants.UNKNOWN) || !iceandfire$isOurs(key)) {
            return;
        }
        KeyMapping pressed = MAP.get(key);
        for (KeyMapping mapping : ALL.values()) {
            if (mapping != pressed && iceandfire$isOn(mapping, key)) {
                mapping.setDown(held);
            }
        }
    }

    @Inject(method = "click", at = @At("TAIL"))
    private static void iceandfire$clickAll(InputConstants.Key key, CallbackInfo ci) {
        if (key.equals(InputConstants.UNKNOWN) || !iceandfire$isOurs(key)) {
            return;
        }
        KeyMapping pressed = MAP.get(key);
        for (KeyMapping mapping : ALL.values()) {
            if (mapping != pressed && iceandfire$isOn(mapping, key)) {
                ((KeyMappingMixin) (Object) mapping).clickCount++;
            }
        }
    }
}
