package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.concurrent.Callable;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import dev.modding.legacyconnector.core.swap.AbstractPlayerSwaps;
import dev.modding.legacyconnector.core.swap.ClassSwaps;
import dev.modding.legacyconnector.core.swap.PlayerSwapRuntime;
import dev.modding.legacyconnector.core.swap.SwapSlot;

/**
 * 1.12.2's side of the class swap ({@link ClassSwaps}): a coremod that made {@code PlayerList} construct a mod subclass of {@code EntityPlayerMP} (and
 * {@code PlayerControllerMP} one of {@code EntityPlayerSP}, {@code NetHandlerPlayClient} one of {@code EntityOtherPlayerMP}) gets its class as the legacy
 * view of the matching modern player; the methods that class overrides are run from the modern player by the {@code PlayerSwap*Mixin}s.
 */
public final class PlayerSwaps1122 extends AbstractPlayerSwaps {
    private static final PlayerSwaps1122 INSTANCE = new PlayerSwaps1122();

    private PlayerSwaps1122() {}

    /** Called when the 1.12.2 bridges start: forwards a swapped class's overrides, reports the swaps once the server starts. */
    public static void register(net.minecraftforge.eventbus.api.IEventBus gameBus) {
        if (!ClassSwaps.ACTIVE) return;
        PlayerSwapRuntime.register(INSTANCE);
        gameBus.addListener((net.minecraftforge.event.server.ServerStartingEvent e) -> INSTANCE.report());
        if (ClassSwaps.NON_PLAYER) {
            // a swapped entity class needs its view before the first dispatch: make it when the entity joins (the view is the mod subclass)
            gameBus.addListener((net.minecraftforge.event.entity.EntityJoinLevelEvent e) -> {
                if (!(e.getEntity() instanceof Player) && INSTANCE.hasSwap(e.getEntity())) EntityBridge1122.wrap(e.getEntity());
            });
        }
    }

    /** The shim class the legacy view of a non-player entity would be, as the Minecraft class name; null when the entity has no vanilla legacy class. */
    private String nonPlayerClass(net.minecraft.world.entity.Entity entity) {
        if (!ClassSwaps.NON_PLAYER) return null;
        String name = dev.modding.legacyconnector.v1_12_2.entity.VanillaEntities1122.mcc$legacyNameOf(entity.getType());
        Class<?> cls = name == null ? null : dev.modding.legacyconnector.v1_12_2.entity.VanillaEntities1122.mcc$legacyClass(name);
        return cls == null || !cls.getName().startsWith(shim()) ? null : cls.getName().substring(shim().length()).replace('.', '/');
    }

    /** The view for {@code EntityBridge1122.create}: the swapped mod class, or null. */
    public static Entity view(net.minecraft.world.entity.Entity modern) {
        return (Entity) INSTANCE.swappedView(modern);
    }

    @Override
    protected String mc() {
        return "1.12.2";
    }

    @Override
    protected String shim() {
        return "legacyconnector.v1_12_2.";
    }

    @Override
    protected String vanillaClass(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof Player player)) return nonPlayerClass(entity);
        if (player instanceof ServerPlayer) return "net/minecraft/entity/player/EntityPlayerMP";
        if (!player.level().isClientSide()) return null;
        for (Class<?> c = player.getClass(); c != null; c = c.getSuperclass()) {
            String n = c.getName();
            if (n.equals("net.minecraft.client.player.LocalPlayer")) return "net/minecraft/client/entity/EntityPlayerSP";
            if (n.equals("net.minecraft.client.player.RemotePlayer")) return "net/minecraft/client/entity/EntityOtherPlayerMP";
        }
        return null;
    }

    @Override
    protected Object currentView(net.minecraft.world.entity.Entity entity) {
        // an entity the layer hosts already runs its legacy object's overrides from its own methods; a swap dispatch would run them twice
        // and turn the legacy super call (the host's modern method) into a loop back to the override
        if (entity instanceof dev.modding.legacyconnector.v1_12_2.entity.Host1122) return null;
        if (!(entity instanceof Player player)) return EntityBridge1122.existing(entity);
        return EntityBridge1122.wrap(player);
    }

    @Override
    protected Object construct(net.minecraft.world.entity.Entity player, Callable<?> constructor) throws ReflectiveOperationException {
        Entity view = (Entity) EntityBridge1122.construct(player, constructor);
        if (view.mcc$entity != player) view.mcc$entity = player;
        return view;
    }

    @Override
    protected Object argument(Class<?> type, net.minecraft.world.entity.Entity player) {
        if (legacyconnector.v1_12_2.net.minecraft.world.World.class.isAssignableFrom(type)) {
            var world = WorldBridge1122.wrap(player.level());
            return type.isInstance(world) ? world : null;
        }
        if (type == legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer.class) return legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer.mcc$instance();
        if (type == com.mojang.authlib.GameProfile.class && player instanceof Player p) return p.getGameProfile();
        if (type == legacyconnector.v1_12_2.net.minecraft.client.Minecraft.class) return legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft();
        return null; // managers, connections, statistics, the recipe book: the view takes those from the modern player
    }

    @Override
    protected String methodName(SwapSlot slot) {
        return switch (slot) {
            case TICK -> "onUpdate";
            case LIVING_UPDATE -> "onLivingUpdate";
            case RIDE -> "updateRidden";
            case DISMOUNT -> "dismountRidingEntity";
            case MOUNT -> "startRiding";
            case MOVE -> "move";
            case WAKE -> "wakeUpPlayer";
            case HURT -> "attackEntityFrom";
            case KNOCKBACK -> "knockBack";
            case SPECTATOR -> "isSpectator";
            case SNEAKING -> "isSneaking";
            case IN_WALL -> "isEntityInsideOpaqueBlock";
            case SERVER_WORLD -> "isServerWorld";
            case EYE_HEIGHT -> "getEyeHeight";
            case BED_ORIENTATION -> "getBedOrientationInDegrees";
            case CAPE -> "getLocationCape";
            case BRIGHTNESS -> "getBrightnessForRender";
            case CLONE -> "copyFrom";
            case PORTAL -> "setPortal";
            case TRAVEL, JUMP, LADDER, ACTION_STATE, EXHAUSTION, MOVEMENT_STAT, SPRINTING, WALKING, PUSH_OUT -> null; // not forwarded for 1.12.2 yet (added for 1.7.10's in-place swaps)
        };
    }

    @Override
    protected int arity(SwapSlot slot) {
        return switch (slot) {
            case MOVE, KNOCKBACK -> 4;
            case WAKE -> 3;
            case HURT, MOUNT, CLONE -> 2;
            case PORTAL -> 1;
            default -> 0;
        };
    }

    @Override
    public Object invoke(net.minecraft.world.entity.Entity player, SwapSlot slot, Object a, Object b, Object c) {
        Entity view = EntityBridge1122.wrap(player);
        switch (slot) {
            case TICK -> view.onUpdate();
            case LIVING_UPDATE -> ((legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase) view).onLivingUpdate();
            case RIDE -> view.updateRidden();
            case DISMOUNT -> view.dismountRidingEntity();
            case MOUNT -> {
                return view.startRiding(EntityBridge1122.wrap((net.minecraft.world.entity.Entity) a), (Boolean) b);
            }
            case MOVE -> {
                var pos = (net.minecraft.world.phys.Vec3) b;
                view.move(legacyconnector.v1_12_2.net.minecraft.entity.MoverType.valueOf(((net.minecraft.world.entity.MoverType) a).name()), pos.x, pos.y, pos.z);
            }
            case WAKE -> ((legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer) view).wakeUpPlayer((Boolean) a, (Boolean) b, !(Boolean) a);
            case HURT -> {
                return view.attackEntityFrom(legacyconnector.v1_12_2.net.minecraft.util.DamageSource.mcc$of((net.minecraft.world.damagesource.DamageSource) a), (Float) b);
            }
            case KNOCKBACK -> ((legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase) view).knockBack(null, (float) (double) (Double) a, (Double) b, (Double) c);
            case SPECTATOR -> {
                return ((legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer) view).isSpectator();
            }
            case SNEAKING -> {
                return view.isSneaking();
            }
            case IN_WALL -> {
                return view.isEntityInsideOpaqueBlock();
            }
            case SERVER_WORLD -> {
                return view.isServerWorld();
            }
            case EYE_HEIGHT -> {
                return view.getEyeHeight();
            }
            case BED_ORIENTATION -> {
                return PlayerSwapRuntime.bedDirection(((legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer) view).getBedOrientationInDegrees());
            }
            case CAPE -> {
                var cape = ((legacyconnector.v1_12_2.net.minecraft.client.entity.AbstractClientPlayer) view).getLocationCape();
                return cape == null ? PlayerSwapRuntime.VOID : cape.mcc$modern();
            }
            case BRIGHTNESS -> {
                return view.getBrightnessForRender();
            }
            case CLONE -> ((legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP) view).copyFrom(
                    (legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP) EntityBridge1122.wrap((net.minecraft.world.entity.Entity) a), (Boolean) b);
            case PORTAL -> view.setPortal(legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.mcc$of((net.minecraft.core.BlockPos) b));
        }
        return PlayerSwapRuntime.VOID;
    }
}
