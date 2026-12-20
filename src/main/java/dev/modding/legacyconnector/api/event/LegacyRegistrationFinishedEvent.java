package dev.modding.legacyconnector.api.event;

import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.event.IModBusEvent;

/** Phase {@code REGISTERED}: every legacy mod ran preInit, init and postInit; all their blocks, items and entities are registered. */
public class LegacyRegistrationFinishedEvent extends Event implements IModBusEvent {}
