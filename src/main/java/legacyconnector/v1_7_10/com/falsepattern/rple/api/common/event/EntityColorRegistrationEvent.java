package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.event;

import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.entity.RPLEEntityColorRegistry;

/** Posted once on FML's common bus when the light colors are first needed (after every mod loaded). */
public final class EntityColorRegistrationEvent extends legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event {
    private final RPLEEntityColorRegistry registry;

    public EntityColorRegistrationEvent(RPLEEntityColorRegistry registry) {
        this.registry = registry;
    }

    public RPLEEntityColorRegistry registry() {
        return registry;
    }
}
