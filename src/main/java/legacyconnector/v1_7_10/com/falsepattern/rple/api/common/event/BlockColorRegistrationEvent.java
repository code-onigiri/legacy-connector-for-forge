package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.event;

import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.colorizer.RPLEBlockColorRegistry;

/** Posted once on FML's common bus when the light colors are first needed (after every mod loaded). */
public final class BlockColorRegistrationEvent extends legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event {
    private final RPLEBlockColorRegistry registry;

    public BlockColorRegistrationEvent(RPLEBlockColorRegistry registry) {
        this.registry = registry;
    }

    public RPLEBlockColorRegistry registry() {
        return registry;
    }
}
