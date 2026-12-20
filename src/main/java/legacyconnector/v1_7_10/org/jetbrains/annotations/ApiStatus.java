package legacyconnector.v1_7_10.org.jetbrains.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** JetBrains' API status markers for legacy mods: markers with no effect. */
public final class ApiStatus {
    private ApiStatus() {}

    @Documented @Retention(RetentionPolicy.CLASS) public @interface Experimental {}
    @Documented @Retention(RetentionPolicy.CLASS) public @interface Internal {}
    @Documented @Retention(RetentionPolicy.CLASS) public @interface Obsolete { String since() default ""; }
    @Documented @Retention(RetentionPolicy.CLASS) public @interface ScheduledForRemoval { String inVersion() default ""; }
    @Documented @Retention(RetentionPolicy.CLASS) public @interface AvailableSince { String value(); }
    @Documented @Retention(RetentionPolicy.CLASS) public @interface NonExtendable {}
    @Documented @Retention(RetentionPolicy.CLASS) public @interface OverrideOnly {}
}
