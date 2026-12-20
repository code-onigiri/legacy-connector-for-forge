package legacyconnector.v1_7_10.org.jetbrains.annotations;

import static java.lang.annotation.ElementType.*;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** JetBrains' {@code @Contract} for legacy mods (they drop their own copy; the layer carries one): a marker with no effect. */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target({METHOD, CONSTRUCTOR})
public @interface Contract {
    String value() default "";
    boolean pure() default false;
    String mutates() default "";
}
