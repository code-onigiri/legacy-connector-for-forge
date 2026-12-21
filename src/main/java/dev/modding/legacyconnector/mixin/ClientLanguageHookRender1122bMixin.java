package dev.modding.legacyconnector.mixin;

import com.google.common.collect.ImmutableMap;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesRender1122b.TRANSLATIONS_LANGUAGE}, {@code TRANSLATIONS_LOADED}): 1.12.2 coremods hooked
 * {@code Locale.loadLocaleDataFiles} to add entries to the translation table, per language before its files and for the whole list. 1.21's
 * {@code ClientLanguage.loadFrom} builds the table the same way (the legacy shim's Locale reads it). A no-op without such a hook.
 */
@CoremodHook
@Mixin(ClientLanguage.class)
public abstract class ClientLanguageHookRender1122bMixin {
    @WrapOperation(method = "loadFrom", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fml/i18n/I18nManager;loadTranslations(Ljava/lang/String;)Ljava/util/Map;", remap = false),
            require = 0)
    private static Map<String, String> legacyconnector$coremodLanguageEntries(String language, Operation<Map<String, String>> original) {
        Map<String, String> loaded = original.call(language);
        return CoremodSitesRender1122b.TRANSLATIONS_LANGUAGE.listed() ? CoremodSitesRender1122b.languageEntries(language, loaded) : loaded;
    }

    @WrapOperation(method = "loadFrom", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMap;copyOf(Ljava/util/Map;)Lcom/google/common/collect/ImmutableMap;",
            ordinal = 0, remap = false), require = 0)
    private static ImmutableMap<String, String> legacyconnector$coremodTranslationsLoaded(Map<String, String> table, Operation<ImmutableMap<String, String>> original,
            @Local(argsOnly = true) List<String> languages) {
        if (CoremodSitesRender1122b.TRANSLATIONS_LOADED.listed()) CoremodSitesRender1122b.fire(CoremodSitesRender1122b.TRANSLATIONS_LOADED, languages, table);
        return original.call(table);
    }
}
