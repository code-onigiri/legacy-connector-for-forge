package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity;
import legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidContainerRegistry.FluidContainerData;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidRegistry;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidTankInfo;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.IFluidContainerItem;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.IFluidHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import dev.modding.legacyconnector.core.Ids;
import dev.modding.legacyconnector.core.registry.LegacyRegistrar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge 1.7.10 fluids -> NeoForge fluids. Each legacy fluid gets a modern fluid and fluid type (not placeable: the
 * legacy fluid block stays a legacy block), tanks of legacy tiles and fluid container items become
 * {@code Capabilities.FluidHandler}, so modern pipes, tanks and Jade/JEI see them.
 */
public final class FluidBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Fluids");
    private static final Map<String, Fluid> MODERN = new HashMap<>() {
        @Override
        public Fluid put(String name, Fluid fluid) {
            NAMES.putIfAbsent(fluid, name);
            return super.put(name, fluid);
        }

        @Override
        public Fluid remove(Object name) {
            Fluid gone = super.remove(name);
            if (gone != null) NAMES.remove(gone, name);
            return gone;
        }
    };
    /** The legacy name of each modern fluid in {@link #MODERN} (the first one registered under it). */
    private static final Map<Fluid, String> NAMES = new java.util.IdentityHashMap<>();

    // Bucket capability lookups can precede register(). Never create a second legacy water or lava mirror.
    static {
        MODERN.put("water", net.minecraft.world.level.material.Fluids.WATER);
        MODERN.put("lava", net.minecraft.world.level.material.Fluids.LAVA);
    }

    private FluidBridge() {}

    /** The modern fluid of every registered legacy fluid, by legacy name (a copy). */
    public static synchronized Map<String, Fluid> modernFluids() {
        return new java.util.LinkedHashMap<>(MODERN);
    }

    /** Registers a modern fluid for every legacy fluid (call while registries are open). */
    public static synchronized void register() {
        for (var e : FluidRegistry.getRegisteredFluids().entrySet()) {
            String name = e.getKey();
            if (MODERN.containsKey(name)) continue;
            try {
                var legacy = e.getValue();
                String namespace = ownerNamespace(legacy);
                ResourceLocation id = new ResourceLocation(namespace, Ids.normalizePath(name).replace('/', '_'));
                if (BuiltInRegistries.FLUID.containsKey(id)) id = new ResourceLocation("legacyconnector", id.getNamespace() + "_" + id.getPath());
                LegacyFluidType type = new LegacyFluidType(name, legacy);
                LegacyRegistrar.register(net.minecraftforge.registries.ForgeRegistries.FLUID_TYPES, id, type);
                Fluid modern = new LegacyModernFluid(type);
                LegacyRegistrar.register(BuiltInRegistries.FLUID, id, modern);
                MODERN.put(name, modern);
                // Keep the old registry ID readable in saves, but exchange native milk with buckets.
                if ("milk".equals(name) && ForgeMod.MILK.isPresent()) MODERN.put(name, ForgeMod.MILK.get());
            } catch (RuntimeException | LinkageError ex) {
                LOG.warn("Could not register the modern fluid of {}", name, ex);
            }
        }
        LOG.info("Registered {} legacy fluid(s) as modern fluids", MODERN.size());
    }

    private static String ownerNamespace(legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid fluid) {
        var block = fluid.getBlock();
        if (block != null && !fluid.mcc$blockFromConstructor) {
            if (block.mcc$modern != null) return BuiltInRegistries.BLOCK.getKey(block.mcc$modern).getNamespace();
        }
        return "legacyconnector";
    }

    public static synchronized FluidStack toModern(legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack stack) {
        if (stack == null || stack.amount <= 0 || stack.getFluid() == null) return FluidStack.EMPTY;
        Fluid fluid = MODERN.get(stack.getFluid().getName());
        if (fluid == null) return FluidStack.EMPTY;
        return stack.tag == null ? new FluidStack(fluid, stack.amount) : new FluidStack(fluid, stack.amount, stack.tag.mcc$modern());
    }

    /**
     * A modern stack as a legacy one. A modern fluid no legacy mod registered (another mod's oil, a modded bucket's content) gets a legacy
     * fluid on first use ({@link #legacyFor}), so legacy tanks, pipes and containers accept it like Forge 1.7.10 mods' own fluids.
     */
    public static legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack fromModern(FluidStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        var legacy = legacyFor(stack.getFluid());
        if (legacy == null) return null;
        var tag = stack.getTag();
        return new legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack(legacy, stack.getAmount(),
                tag == null ? null : new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound(tag));
    }

    /**
     * The legacy fluid of a modern one: the legacy mod's own, or a mirror created now for a fluid that only exists in modern form (named
     * like its registry path, or {@code namespace_path} when a legacy fluid already has that name). Flowing variants map to their source.
     */
    public static synchronized legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid legacyFor(Fluid modern) {
        if (modern == null || modern == net.minecraft.world.level.material.Fluids.EMPTY) return null;
        var known = legacyOf(modern);
        if (known != null) return known;
        if (modern instanceof net.minecraft.world.level.material.FlowingFluid flowing && flowing.getSource() != modern) return legacyFor(flowing.getSource());
        if (modern instanceof LegacyModernFluid) return null;
        var key = BuiltInRegistries.FLUID.getKey(modern);
        if (key == null) return null;
        String name = key.getPath().replace('/', '_');
        if (FluidRegistry.isFluidRegistered(name) || MODERN.containsKey(name)) name = key.getNamespace() + "_" + name;
        if (FluidRegistry.isFluidRegistered(name) || MODERN.containsKey(name)) return null;
        try {
            var type = modern.getFluidType();
            var legacy = new ModernMirrorFluid(name, modern);
            legacy.setLuminosity(type.getLightLevel()).setDensity(type.getDensity()).setTemperature(type.getTemperature()).setViscosity(type.getViscosity());
            MODERN.put(name, modern);
            FluidRegistry.registerFluid(legacy);
            return FluidRegistry.getFluid(name);
        } catch (RuntimeException | LinkageError e) {
            MODERN.remove(name);
            LOG.warn("Could not mirror the modern fluid {} as a legacy fluid", key, e);
            return null;
        }
    }

    /** The modern source fluids by the name {@link #legacyFor} would give their mirror (path, namespace_path, registry id); rebuilt when the registry grows. */
    private static volatile Map<String, Fluid> mirrorIndex = Map.of();
    private static volatile int mirrorIndexSize = -1;

    /**
     * The legacy mirror of the modern fluid a legacy name stands for (null when none): a tanker saved with {@code FluidName=bio_diesel} must
     * find the fluid after a restart, when nothing has asked for the mirror yet ({@code FluidStack.loadFluidStackFromNBT} dropped the contents).
     */
    public static legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid mirrorNamed(String name) {
        if (name == null || name.isEmpty()) return null;
        try {
            int size = BuiltInRegistries.FLUID.size();
            if (size != mirrorIndexSize) {
                Map<String, Fluid> idx = new HashMap<>();
                for (var e : BuiltInRegistries.FLUID.entrySet()) {
                    Fluid f = e.getValue();
                    if (f == net.minecraft.world.level.material.Fluids.EMPTY || f instanceof LegacyModernFluid) continue;
                    if (f instanceof net.minecraft.world.level.material.FlowingFluid flowing && flowing.getSource() != f) continue;
                    var key = e.getKey().location();
                    idx.putIfAbsent(key.getPath().replace('/', '_'), f);
                    // legacy names had no separators: Forestry's "seedoil" is forestry:seed_oil
                    idx.putIfAbsent(key.getPath().replace("/", "").replace("_", ""), f);
                    idx.put(key.getNamespace() + "_" + key.getPath().replace('/', '_'), f);
                    idx.put(key.toString(), f);
                }
                mirrorIndex = idx;
                mirrorIndexSize = size;
            }
            Fluid modern = mirrorIndex.get(name);
            return modern == null ? null : legacyFor(modern);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /**
     * A legacy fluid standing for a fluid of a modern mod: the name the translation has for it, the texture from its client extension (the
     * tanker draws {@code getStillIcon} from the block atlas) and its tint, instead of a name with no translation and no icon.
     */
    public static final class ModernMirrorFluid extends legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid {
        private final Fluid modern;
        private legacyconnector.v1_7_10.net.minecraft.util.IIcon still;
        private legacyconnector.v1_7_10.net.minecraft.util.IIcon flowing;

        /** The modern fluid this one stands for. */
        public Fluid modern() {
            return modern;
        }

        ModernMirrorFluid(String name, Fluid modern) {
            super(name);
            this.modern = modern;
            this.unlocalizedName = modern.getFluidType().getDescriptionId();
        }

        @Override
        public String getUnlocalizedName() {
            return unlocalizedName;
        }

        @Override
        public String getLocalizedName() {
            return net.minecraft.network.chat.Component.translatable(unlocalizedName).getString();
        }

        @Override
        public legacyconnector.v1_7_10.net.minecraft.util.IIcon getStillIcon() {
            if (still == null) still = icon(true);
            return still;
        }

        @Override
        public legacyconnector.v1_7_10.net.minecraft.util.IIcon getFlowingIcon() {
            if (flowing == null) flowing = icon(false);
            return flowing;
        }

        private legacyconnector.v1_7_10.net.minecraft.util.IIcon icon(boolean still) {
            if (!net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) return null;
            try {
                var ext = net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(modern);
                ResourceLocation tex = still ? ext.getStillTexture() : ext.getFlowingTexture();
                return tex == null ? null : legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureAtlasSprite.makeAtlasSprite(tex.toString());
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }

        @Override
        public int getColor() {
            if (!net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) return 0xFFFFFF;
            try {
                return net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(modern).getTintColor() & 0xFFFFFF;
            } catch (RuntimeException | LinkageError e) {
                return 0xFFFFFF;
            }
        }
    }

    /** Whether the fluid type is the one this bridge made for a legacy fluid. */
    public static boolean isHostedType(net.minecraftforge.fluids.FluidType type) {
        return type instanceof LegacyFluidType;
    }

    /** The modern fluid of a legacy one, or null. */
    public static synchronized Fluid modernOf(legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid legacy) {
        return legacy == null ? null : MODERN.get(legacy.getName());
    }

    /** The legacy fluid of a modern one, or null. */
    public static synchronized legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid legacyOf(Fluid modern) {
        String name = NAMES.get(modern);
        return name == null ? null : FluidRegistry.getFluid(name);
    }

    // ------------------------------------------------------------------ modern fluid containers

    /**
     * Forge's {@code FluidContainerRegistry} only knew the containers mods registered. Buckets and other containers of modern fluids (any
     * item with a NeoForge fluid handler) answer through their capability instead, so a legacy tank (Traincraft's tankers, BuildCraft's
     * tanks) fills from and into them as it does from a bucket a legacy mod registered. Legacy fluid-container items are left to the registry.
     */
    private static net.minecraftforge.fluids.capability.IFluidHandlerItem containerHandler(legacyconnector.v1_7_10.net.minecraft.item.ItemStack container) {
        if (container == null || container.getItem() == null || container.getItem() instanceof IFluidContainerItem) return null;
        var modern = container.mcc$modern();
        if (modern == null || modern.isEmpty()) return null;
        var handler = modern.copyWithCount(1).getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
        return handler instanceof ItemHandler ? null : handler;
    }

    /** The fluid a modern filled container holds (one tank), as a legacy stack, or null. */
    public static legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack containerFluid(legacyconnector.v1_7_10.net.minecraft.item.ItemStack container) {
        var handler = containerHandler(container);
        if (handler == null || handler.getTanks() < 1) return null;
        return fromModern(handler.getFluidInTank(0));
    }

    /** The empty stack of a modern empty container (a handler whose tank holds nothing). */
    public static boolean isModernEmptyContainer(legacyconnector.v1_7_10.net.minecraft.item.ItemStack container) {
        var handler = containerHandler(container);
        return handler != null && handler.getTanks() >= 1 && handler.getFluidInTank(0).isEmpty() && handler.getTankCapacity(0) > 0;
    }

    /** What a modern container holds when full (the capacity of its first tank), or 0. */
    public static int containerCapacity(legacyconnector.v1_7_10.net.minecraft.item.ItemStack container) {
        var handler = containerHandler(container);
        return handler == null || handler.getTanks() < 1 ? 0 : handler.getTankCapacity(0);
    }

    /** The container filled with {@code fluid} (a full container's worth, as the registry did), or null. */
    public static legacyconnector.v1_7_10.net.minecraft.item.ItemStack fillContainer(legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack fluid,
            legacyconnector.v1_7_10.net.minecraft.item.ItemStack container) {
        var handler = containerHandler(container);
        var modern = toModern(fluid);
        if (handler == null || modern.isEmpty() || handler.getTanks() < 1) return null;
        int capacity = handler.getTankCapacity(0);
        if (capacity <= 0 || modern.getAmount() < capacity) return null;
        if (handler.fill(new FluidStack(modern, capacity), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) != capacity) return null;
        return legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(handler.getContainer());
    }

    /** What is left of a filled modern container after emptying it (a bucket's empty bucket), or null when nothing is. */
    public static legacyconnector.v1_7_10.net.minecraft.item.ItemStack drainContainer(legacyconnector.v1_7_10.net.minecraft.item.ItemStack container) {
        var handler = containerHandler(container);
        if (handler == null || handler.getTanks() < 1) return null;
        var held = handler.getFluidInTank(0);
        if (held.isEmpty() || handler.drain(held, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty()) return null;
        var rest = handler.getContainer();
        return rest.isEmpty() ? null : legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(rest);
    }

    // ------------------------------------------------------------------ capabilities

    // Registry-only cells change item or metadata as a unit. Index both ends without
    // calling the registry's modern fallback from inside the capability.
    private static final Map<Object, java.util.Collection<FluidContainerData>> CONTAINERS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final ResourceLocation ITEM_CAP = new ResourceLocation("legacyconnector", "fluid_item_1710");

    public static void registerContainer(FluidContainerData data) {
        var filled = data.filledContainer.getItem();
        if (filled == null) return;
        CONTAINERS.computeIfAbsent(filled, k -> new java.util.concurrent.ConcurrentLinkedQueue<>()).add(data);
        var empty = data.emptyContainer == null ? null : data.emptyContainer.getItem();
        if (empty != null && empty != filled)
            CONTAINERS.computeIfAbsent(empty, k -> new java.util.concurrent.ConcurrentLinkedQueue<>()).add(data);
    }

    public static void onAttachItemCapabilities(AttachCapabilitiesEvent<ItemStack> event) {
        var stack = event.getObject();
        // A native bottle's potion data isn't present until after capability attachment.
        if (stack.getItem() instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemHolder holder) {
            var item = holder.legacyItem();
            if (item == null || !(item instanceof IFluidContainerItem) && !CONTAINERS.containsKey(item)) return;
        }
        event.addCapability(ITEM_CAP, new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, Direction side) {
                if (cap != ForgeCapabilities.FLUID_HANDLER_ITEM || stack.isEmpty()) return LazyOptional.empty();
                var handler = new ItemHandler(stack);
                return handler.getTankCapacity(0) > 0 ? LazyOptional.of(() -> handler).cast() : LazyOptional.empty();
            }
        });
    }

    /** The Forge fluid handler of a legacy Forge {@code IFluidHandler} tile entity seen from {@code side} (public API adapter), or null. */
    public static net.minecraftforge.fluids.capability.IFluidHandler forTile(Object legacy, Direction side) {
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraftforge.fluids.IFluidTank tank && !(legacy instanceof IFluidHandler)) return new TankHandler(tank);
        if (!(legacy instanceof IFluidHandler handler)) return null;
        ForgeDirection from = side == null ? ForgeDirection.UNKNOWN : ForgeDirection.getOrientation(side.get3DDataValue());
        return new TileHandler(handler, from);
    }

    /** A tile that is itself a Forge {@code IFluidTank} (and no IFluidHandler): one tank, every side. */
    private record TankHandler(legacyconnector.v1_7_10.net.minecraftforge.fluids.IFluidTank tank) implements net.minecraftforge.fluids.capability.IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int i) {
            return toModern(tank.getFluid());
        }

        @Override
        public int getTankCapacity(int i) {
            return tank.getCapacity();
        }

        @Override
        public boolean isFluidValid(int i, FluidStack stack) {
            var current = tank.getFluid();
            return legacyOf(stack.getFluid()) != null && (current == null || current.amount <= 0 || current.getFluid() == legacyOf(stack.getFluid()));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            var legacy = fromModern(resource);
            return legacy == null ? 0 : tank.fill(legacy, action.execute());
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            var current = tank.getFluid();
            if (resource.isEmpty() || current == null || current.amount <= 0 || !toModern(current).isFluidEqual(resource)) return FluidStack.EMPTY;
            return toModern(tank.drain(resource.getAmount(), action.execute()));
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return maxDrain <= 0 ? FluidStack.EMPTY : toModern(tank.drain(maxDrain, action.execute()));
        }
    }

    private record TileHandler(IFluidHandler tile, ForgeDirection from) implements net.minecraftforge.fluids.capability.IFluidHandler {
        @Override
        public int getTanks() {
            FluidTankInfo[] info = tile.getTankInfo(from);
            return info == null ? 0 : info.length;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            FluidTankInfo[] info = tile.getTankInfo(from);
            return info == null || tank >= info.length ? FluidStack.EMPTY : toModern(info[tank].fluid);
        }

        @Override
        public int getTankCapacity(int tank) {
            FluidTankInfo[] info = tile.getTankInfo(from);
            return info == null || tank >= info.length ? 0 : info[tank].capacity;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            var legacy = legacyOf(stack.getFluid());
            return legacy != null && tile.canFill(from, legacy);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            var legacy = fromModern(resource);
            if (legacy == null || !tile.canFill(from, legacy.getFluid())) return 0;
            return tile.fill(from, legacy, action.execute());
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            var legacy = fromModern(resource);
            if (legacy == null || !tile.canDrain(from, legacy.getFluid())) return FluidStack.EMPTY;
            return toModern(tile.drain(from, legacy, action.execute()));
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0) return FluidStack.EMPTY;
            FluidTankInfo[] info = tile.getTankInfo(from);
            if (info != null) {
                for (FluidTankInfo i : info) {
                    if (i.fluid != null && i.fluid.amount > 0 && tile.canDrain(from, i.fluid.getFluid())) {
                        return toModern(tile.drain(from, maxDrain, action.execute()));
                    }
                }
            }
            return FluidStack.EMPTY;
        }
    }

    private static final class ItemHandler implements IFluidHandlerItem {
        private ItemStack stack;
        private IFluidContainerItem item;
        private FluidContainerData registered;

        ItemHandler(ItemStack stack) {
            setContainer(stack);
        }

        private void setContainer(ItemStack value) {
            stack = value;
            registered = null;
            item = null;
            if (stack.isEmpty()) return;
            var view = legacy();
            var type = view.getItem();
            if (type instanceof IFluidContainerItem dynamic && dynamic.getCapacity(view) > 0) {
                item = dynamic;
                return;
            }
            for (var data : CONTAINERS.getOrDefault(type, java.util.List.of())) {
                if (data.fluid.amount > 0 && (data.filledContainer.isItemEqual(view) || view.isItemEqual(data.emptyContainer))) {
                    registered = data;
                    break;
                }
            }
        }

        private legacyconnector.v1_7_10.net.minecraft.item.ItemStack legacy() {
            return legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        }

        @Override
        public ItemStack getContainer() {
            return stack;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (stack.isEmpty()) return FluidStack.EMPTY;
            if (item != null) return toModern(item.getFluid(legacy().copy()));
            return registered != null && registered.filledContainer.isItemEqual(legacy()) ? toModern(registered.fluid) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            if (stack.isEmpty()) return 0;
            return item != null ? item.getCapacity(legacy()) : registered == null ? 0 : registered.fluid.amount;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack s) {
            if (s.isEmpty() || stack.isEmpty()) return false;
            if (item != null) return fill(s, FluidAction.SIMULATE) > 0 || getFluidInTank(tank).isFluidEqual(s);
            return entryFor(s) != null || getFluidInTank(tank).isFluidEqual(s);
        }

        private FluidContainerData entryFor(FluidStack resource) {
            var view = legacy();
            for (var data : CONTAINERS.getOrDefault(view.getItem(), java.util.List.of())) {
                if (data.fluid.amount > 0 && view.isItemEqual(data.emptyContainer) && toModern(data.fluid).isFluidEqual(resource)) return data;
            }
            return null;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (stack.getCount() != 1 || resource.isEmpty()) return 0;
            if (item != null) {
                var fluid = fromModern(resource);
                if (fluid == null) return 0;
                // Some legacy containers write NBT or swap items even when doFill is false.
                return item.fill(action.execute() ? legacy() : legacy().copy(), fluid, action.execute());
            }
            var data = entryFor(resource);
            if (data == null || resource.getAmount() < data.fluid.amount) return 0;
            if (action.execute()) setContainer(data.filledContainer.copy().mcc$modern());
            return data.fluid.amount;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            FluidStack current = getFluidInTank(0);
            if (current.isEmpty() || !current.isFluidEqual(resource)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (stack.getCount() != 1 || maxDrain <= 0) return FluidStack.EMPTY;
            if (item != null) return toModern(item.drain(action.execute() ? legacy() : legacy().copy(), maxDrain, action.execute()));
            var held = getFluidInTank(0);
            if (held.isEmpty() || maxDrain < held.getAmount()) return FluidStack.EMPTY;
            if (action.execute()) setContainer(registered.emptyContainer == null ? ItemStack.EMPTY : registered.emptyContainer.copy().mcc$modern());
            return held;
        }
    }

    // ------------------------------------------------------------------ the modern fluid objects

    private static final java.util.Set<String> REPORTED_TEXTURES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * The block atlas sprite for a legacy fluid's still or flowing icon. Mods set the icons in TextureStitchEvent.Post (Traincraft's diesel
     * and refined fuel read them off their fluid block), which may not have run (or may have named a sprite the atlas lacks): candidates are
     * tried in order, the fluid's own icon first, then the icons of its fluid block, and a sprite the atlas does not have is skipped
     * (JEI and Jade showed the missing texture).
     */
    private static ResourceLocation resolveTexture(legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid legacy, boolean still) {
        java.util.List<legacyconnector.v1_7_10.net.minecraft.util.IIcon> icons = new java.util.ArrayList<>();
        try {
            icons.add(still ? legacy.getStillIcon() : legacy.getFlowingIcon());
            icons.add(legacy.getStillIcon());
            icons.add(legacy.getFlowingIcon());
            var block = legacy.getBlock();
            if (block != null) {
                icons.add(block.getIcon(still ? 1 : 2, 0));
                icons.add(block.getIcon(1, 0));
                icons.add(block.getIcon(2, 0));
            }
        } catch (RuntimeException | LinkageError e) {
            // a throwing icon lookup: the candidates found so far are used
        }
        ResourceLocation first = null;
        for (var icon : icons) {
            if (icon == null) continue;
            String modern = icon.mcc$modernName();
            if (modern == null || modern.equals("minecraft:missingno")) continue;
            // an atlas sprite's name already carries its folder (reactorcraft:blocks/fluid/sodium, legacyconnector:block/legacy_water_still,
            // an item's sprite for a liquid that is an item); only a bare legacy icon name gets the block folder (it was added twice:
            // reactorcraft:blocks/blocks/fluid/sodium)
            String path = modern.substring(modern.indexOf(':') + 1);
            ResourceLocation loc = path.startsWith("blocks/") || path.startsWith("block/") || path.startsWith("items/") && !modern.startsWith("minecraft:")
                    || path.startsWith("item/") ? new ResourceLocation(modern)
                    : new ResourceLocation(dev.modding.legacyconnector.v1_7_10.Assets1710.texture(modern, true));
            if (first == null) first = loc;
            if (inBlockAtlas(loc)) return loc;
        }
        if (REPORTED_TEXTURES.add(legacy.getName())) {
            LOG.warn("Legacy fluid {} has no usable {} sprite (icon {}); it shows the missing texture", legacy.getName(), still ? "still" : "flowing",
                    first == null ? "not set" : first);
        }
        return first != null ? first : new ResourceLocation("minecraft:missingno");
    }

    /** Whether the client's block atlas holds the sprite (true when the atlas cannot be asked yet). */
    private static boolean inBlockAtlas(ResourceLocation sprite) {
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc == null || mc.getModelManager() == null) return true;
            var atlas = dev.modding.legacyconnector.core.client.StitchedAtlases.blocks();
            if (atlas == null) return true;
            return atlas.getSprite(sprite) != atlas.getSprite(net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation());
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }

    private static final class LegacyFluidType extends FluidType {
        private final String name;

        LegacyFluidType(String name, legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid legacy) {
            super(FluidType.Properties.create().descriptionId("fluid." + name.replace(':', '.'))
                    .density(legacy.getDensity()).temperature(legacy.getTemperature()).viscosity(legacy.getViscosity())
                    .lightLevel(Math.max(0, Math.min(15, legacy.getLuminosity()))).canSwim(false).canDrown(false).supportsBoating(false));
            this.name = name;
        }

        // what a legacy script set on the legacy fluid after it was built (core/scripts/ScriptLegacyProperties): every reading asks it
        @Override
        public int getTemperature() {
            var legacy = FluidRegistry.getFluid(name);
            return legacy == null ? super.getTemperature() : legacy.getTemperature();
        }

        @Override
        public int getDensity() {
            var legacy = FluidRegistry.getFluid(name);
            return legacy == null ? super.getDensity() : legacy.getDensity();
        }

        @Override
        public int getViscosity() {
            var legacy = FluidRegistry.getFluid(name);
            return legacy == null ? super.getViscosity() : Math.max(1, legacy.getViscosity());
        }

        @Override
        public net.minecraft.network.chat.Component getDescription(FluidStack stack) {
            var legacy = FluidRegistry.getFluid(name);
            String text = legacy == null ? name : legacy.getLocalizedName();
            return net.minecraft.network.chat.Component.literal(text);
        }

        @Override
        public net.minecraft.network.chat.Component getDescription() {
            return getDescription(FluidStack.EMPTY);
        }

        @Override
        public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
            consumer.accept(new IClientFluidTypeExtensions() {
                private ResourceLocation texture(boolean still) {
                    var legacy = FluidRegistry.getFluid(name);
                    return legacy == null ? new ResourceLocation("minecraft:missingno") : resolveTexture(legacy, still);
                }

                @Override
                public ResourceLocation getStillTexture() {
                    return texture(true);
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return texture(false);
                }
            });
        }
    }

    /** A source-only fluid that exists for stacks and tanks; the world holds the legacy fluid block instead. */
    private static final class LegacyModernFluid extends Fluid {
        private final FluidType type;

        LegacyModernFluid(FluidType type) {
            this.type = type;
        }

        @Override
        public FluidType getFluidType() {
            return type;
        }

        @Override
        public net.minecraft.world.item.Item getBucket() {
            return Items.AIR;
        }

        @Override
        protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction) {
            return true;
        }

        @Override
        protected Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
            return Vec3.ZERO;
        }

        @Override
        public int getTickDelay(net.minecraft.world.level.LevelReader level) {
            return 0;
        }

        @Override
        public float getExplosionResistance() {
            return 0;
        }

        @Override
        public float getHeight(FluidState state, BlockGetter level, BlockPos pos) {
            return 1;
        }

        @Override
        public float getOwnHeight(FluidState state) {
            return 1;
        }

        @Override
        protected BlockState createLegacyBlock(FluidState state) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public VoxelShape getShape(FluidState state, BlockGetter level, BlockPos pos) {
            return Shapes.empty();
        }
    }
}
