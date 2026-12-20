package legacyconnector.v1_12_2.org.jetbrains.annotations;

import static java.lang.annotation.ElementType.*;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** JetBrains' {@code @PropertyKey} for legacy mods (they drop their own copy; the layer carries one): a marker with no effect. */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target({PARAMETER, FIELD, LOCAL_VARIABLE, TYPE_USE})
public @interface PropertyKey {
    String resourceBundle();
}
