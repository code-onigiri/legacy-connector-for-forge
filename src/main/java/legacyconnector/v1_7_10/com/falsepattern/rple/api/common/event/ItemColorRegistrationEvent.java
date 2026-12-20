package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.event;

import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.item.RPLEItemColorRegistry;

/** Posted once on FML's common bus when the light colors are first needed (after every mod loaded). */
public final class ItemColorRegistrationEvent extends legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event {
    private final RPLEItemColorRegistry registry;

    public ItemColorRegistrationEvent(RPLEItemColorRegistry registry) {
        this.registry = registry;
    }

    public RPLEItemColorRegistry registry() {
        return registry;
    }
}
