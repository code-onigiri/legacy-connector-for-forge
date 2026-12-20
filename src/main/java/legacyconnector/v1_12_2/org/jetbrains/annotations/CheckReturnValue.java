package legacyconnector.v1_12_2.org.jetbrains.annotations;

import static java.lang.annotation.ElementType.*;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** JetBrains' {@code @CheckReturnValue} for legacy mods (they drop their own copy; the layer carries one): a marker with no effect. */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target({METHOD, CONSTRUCTOR, TYPE, PACKAGE})
public @interface CheckReturnValue {
}
