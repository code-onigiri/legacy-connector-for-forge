package dev.modding.legacyconnector.v1_12_2.bridge;

import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.core.crossversion.CrossImc;
import dev.modding.legacyconnector.core.crossversion.CrossOreDict;
import dev.modding.legacyconnector.core.crossversion.CrossVersion;

/** The 1.12.2 family's game objects for {@link CrossVersion}. */
public final class CrossVersion1122 {
    private static final String F = "1.12.2";

    private CrossVersion1122() {}

    public static void install() {
        CrossVersion.register(F, "itemstack", legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class, net.minecraft.world.item.ItemStack.class,
                o -> Stacks1122.toModern((legacyconnector.v1_12_2.net.minecraft.item.ItemStack) o),
                o -> Stacks1122.fromModern(modernStack(o)));
        CrossVersion.register(F, "item", legacyconnector.v1_12_2.net.minecraft.item.Item.class, net.minecraft.world.item.Item.class,
                o -> Stacks1122.toModern(new legacyconnector.v1_12_2.net.minecraft.item.ItemStack((legacyconnector.v1_12_2.net.minecraft.item.Item) o)).getItem(),
                o -> Stacks1122.fromModern(modernStack(o)).getItem());
        CrossVersion.register(F, "block", legacyconnector.v1_12_2.net.minecraft.block.Block.class, net.minecraft.world.level.block.Block.class,
                o -> BlockBridge1122.modern((legacyconnector.v1_12_2.net.minecraft.block.Block) o),
                o -> StatesBridge1122.toLegacy(state(o)).getBlock());
        CrossVersion.register(F, "blockstate", legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState.class, BlockState.class,
                o -> StatesBridge1122.toModern((legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState) o),
                o -> StatesBridge1122.toLegacy(state(o)));
        CrossVersion.register(F, "world", legacyconnector.v1_12_2.net.minecraft.world.World.class, net.minecraft.world.level.Level.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.world.World) o).mcc$levelObject(),
                o -> WorldBridge1122.wrap((LevelAccessor) o));
        CrossVersion.register(F, "entity", legacyconnector.v1_12_2.net.minecraft.entity.Entity.class, net.minecraft.world.entity.Entity.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.entity.Entity) o).mcc$entity,
                o -> EntityBridge1122.wrap((net.minecraft.world.entity.Entity) o));
        CrossVersion.register(F, "nbt", legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound.class, net.minecraft.nbt.CompoundTag.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound) o).mcc$modern(),
                o -> new legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound((net.minecraft.nbt.CompoundTag) o));
        CrossVersion.register(F, "fluidstack", legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class, net.minecraftforge.fluids.FluidStack.class,
                o -> FluidBridge1122.toModern((legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack) o),
                o -> FluidBridge1122.fromModern((net.minecraftforge.fluids.FluidStack) o));
        CrossVersion.register(F, "tileentity", legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity.class, net.minecraft.world.level.block.entity.BlockEntity.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity) o).mcc$host,
                o -> {
                    var be = (net.minecraft.world.level.block.entity.BlockEntity) o;
                    // a block entity hosting a 1.12.2 mod's tile is that tile, with the interfaces another version's code asks it for
                    if (be instanceof dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity own && own.legacy() != null) return own.legacy();
                    return TileViews1122.view(be.getLevel() == null ? null : WorldBridge1122.wrap(be.getLevel()), be);
                });
        CrossVersion.registerStates(F, new CrossVersion.States() {
            @Override
            public int meta(Object modernState) {
                var s = StatesBridge1122.toLegacy((BlockState) modernState);
                return s.getBlock().getMetaFromState(s) & 15;
            }

            @Override
            public Object modern(Object block, int meta) {
                return StatesBridge1122.toModern(((legacyconnector.v1_12_2.net.minecraft.block.Block) block).getStateFromMeta(meta));
            }

            @Override
            public boolean owns(net.minecraft.world.level.block.Block modern) {
                return modern instanceof dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block;
            }
        });
        // 1.11 and later code never passes or returns null for these
        CrossVersion.registerEmpty(legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class, () -> legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY);
        CrossVersion.registerEmpty(legacyconnector.v1_12_2.net.minecraft.util.EnumHand.class, () -> legacyconnector.v1_12_2.net.minecraft.util.EnumHand.MAIN_HAND);
        installMoved();
        installShared();
    }

    /** Types 1.8 moved, renamed or split; they meet their 1.7.10 predecessors in the modern type. */
    private static void installMoved() {
        CrossVersion.register(F, "blockpos", legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, net.minecraft.core.BlockPos.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos) o).mcc$modern(),
                o -> legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.mcc$of((net.minecraft.core.BlockPos) o));
        CrossVersion.register(F, "vec3", legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d.class, net.minecraft.world.phys.Vec3.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d) o).mcc$modern(),
                o -> legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d.mcc$of((net.minecraft.world.phys.Vec3) o));
        CrossVersion.register(F, "aabb", legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB.class, net.minecraft.world.phys.AABB.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB) o).mcc$modern(),
                o -> legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB.mcc$of((net.minecraft.world.phys.AABB) o));
        CrossVersion.register(F, "facing", legacyconnector.v1_12_2.net.minecraft.util.EnumFacing.class, net.minecraft.core.Direction.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.util.EnumFacing) o).mcc$modern(),
                o -> legacyconnector.v1_12_2.net.minecraft.util.EnumFacing.mcc$of((net.minecraft.core.Direction) o));
        CrossVersion.register(F, "hand", legacyconnector.v1_12_2.net.minecraft.util.EnumHand.class, net.minecraft.world.InteractionHand.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.util.EnumHand) o).mcc$modern(),
                o -> legacyconnector.v1_12_2.net.minecraft.util.EnumHand.mcc$of((net.minecraft.world.InteractionHand) o));
        CrossVersion.register(F, "location", legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation.class, net.minecraft.resources.ResourceLocation.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation) o).mcc$modern(),
                o -> {
                    var r = (net.minecraft.resources.ResourceLocation) o;
                    return new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(r.getNamespace(), r.getPath());
                });
        CrossVersion.register(F, "potioneffect", legacyconnector.v1_12_2.net.minecraft.potion.PotionEffect.class, net.minecraft.world.effect.MobEffectInstance.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.potion.PotionEffect) o).mcc$toModern(),
                o -> legacyconnector.v1_12_2.net.minecraft.potion.PotionEffect.mcc$fromModern((net.minecraft.world.effect.MobEffectInstance) o));
        CrossVersion.register(F, "hit", legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult.class, net.minecraft.world.phys.HitResult.class,
                o -> ((legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult) o).mcc$modern(),
                o -> legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult.mcc$of((net.minecraft.world.phys.HitResult) o));
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) Client.install();
    }

    /** Sprites exist only where there is an atlas. */
    private static final class Client {
        static void install() {
            CrossVersion.register(F, "sprite", legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite.class,
                    net.minecraft.client.renderer.texture.TextureAtlasSprite.class,
                    o -> ((legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite) o).mcc$modern(),
                    o -> {
                        var modern = (net.minecraft.client.renderer.texture.TextureAtlasSprite) o;
                        var s = new legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite(modern.contents().name().toString());
                        s.mcc$sync(modern);
                        return s;
                    });
        }
    }

    // ---- shared ore dictionary (CrossOreDict) and inter-mod messages (CrossImc) ----

    private static final int WILDCARD = legacyconnector.v1_12_2.net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE;

    private static void installShared() {
        CrossOreDict.register(F, () -> dev.modding.legacyconnector.core.LegacyMods.hasFamily(F), legacyconnector.v1_12_2.net.minecraftforge.oredict.OreDictionary::mcc$registrations, o -> {
            var s = (legacyconnector.v1_12_2.net.minecraft.item.ItemStack) o;
            if (s.isEmpty()) return null;
            boolean wildcard = s.getMetadata() == WILDCARD;
            return new CrossOreDict.Entry(Stacks1122.toModern(wildcard ? new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(s.getItem(), 1, 0) : s), wildcard);
        });
        CrossImc.register(F, legacyconnector.v1_12_2.net.minecraftforge.fml.common.event.FMLInterModComms::mcc$receive);
    }

    /** Adds what other versions registered under {@code name} to a 1.12.2 lookup result (as 1.12.2 stacks, none twice). */
    public static void addForeignOres(String name, java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> out) {
        if (name == null || !CrossOreDict.shared(F)) return;
        var entries = CrossOreDict.foreign(F, name);
        if (entries.isEmpty()) return;
        java.util.Set<Object> have = new java.util.HashSet<>();
        for (var s : out) if (s != null && !s.isEmpty()) have.add(java.util.List.of(s.getItem(), s.getMetadata()));
        for (var e : entries) {
            var s = Stacks1122.fromModern(e.stack().copy());
            if (s == null || s.isEmpty()) continue;
            if (e.wildcard()) s = new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(s.getItem(), 1, WILDCARD);
            if (have.add(java.util.List.of(s.getItem(), s.getMetadata()))) out.add(s);
        }
    }

    /** The names other versions registered the item of a 1.12.2 stack under. */
    public static java.util.Set<String> foreignOreNames(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
        if (stack == null || stack.isEmpty() || !CrossOreDict.shared(F)) return java.util.Set.of();
        var modern = Stacks1122.toModern(stack.getMetadata() == WILDCARD ? new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(stack.getItem(), 1, 0) : stack);
        return modern.isEmpty() ? java.util.Set.of() : CrossOreDict.foreignNamesOf(F, modern.getItem());
    }

    /** The names other versions registered. */
    public static java.util.Set<String> foreignOreNames() {
        return CrossOreDict.shared(F) ? CrossOreDict.foreignNames(F) : java.util.Set.of();
    }

    static net.minecraft.world.item.ItemStack modernStack(Object o) {
        if (o instanceof net.minecraft.world.item.ItemStack s) return s;
        if (o instanceof net.minecraft.world.level.ItemLike i) return new net.minecraft.world.item.ItemStack(i);
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    static BlockState state(Object o) {
        if (o instanceof BlockState s) return s;
        return ((net.minecraft.world.level.block.Block) o).defaultBlockState();
    }
}
