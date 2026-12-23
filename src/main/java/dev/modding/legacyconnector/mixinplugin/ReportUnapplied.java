package dev.modding.legacyconnector.mixinplugin;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a feature mixin whose injectors use {@code require = 0} so that a missing target does not stop the game, but whose target is always there in an
 * unmodified game. {@link MixinSelfCheck} then never takes a missing call for "nothing to hook" (a guard for code that is not loaded): it warns.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface ReportUnapplied {}
