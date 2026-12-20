package dev.modding.legacyconnector.v1_7_10.bridge;

import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.core.crossversion.CrossImc;
import dev.modding.legacyconnector.core.crossversion.CrossOreDict;
import dev.modding.legacyconnector.core.crossversion.CrossVersion;

/** The 1.7.10 family's game objects for {@link CrossVersion} (1.2.5 to 1.6.4 mods use the same classes). */
public final class CrossVersion1710 {
    private static final String F = "1.7.10";

    private CrossVersion1710() {}

    public static void install() {
        CrossVersion.register(F, "itemstack", legacyconnector.v1_7_10.net.minecraft.item.ItemStack.class, net.minecraft.world.item.ItemStack.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.item.ItemStack) o).mcc$modern(),
                o -> legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(modernStack(o)));
        CrossVersion.register(F, "item", legacyconnector.v1_7_10.net.minecraft.item.Item.class, net.minecraft.world.item.Item.class,
                o -> ItemBridge.toModern((legacyconnector.v1_7_10.net.minecraft.item.Item) o, 1, 0).getItem(),
                o -> {
                    var s = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(modernStack(o));
                    return s == null ? null : s.getItem();
                });
        CrossVersion.register(F, "block", legacyconnector.v1_7_10.net.minecraft.block.Block.class, net.minecraft.world.level.block.Block.class,
                o -> BlockBridge.modernBlock((legacyconnector.v1_7_10.net.minecraft.block.Block) o),
                o -> BlockBridge.legacyBlock(state(o)));
        CrossVersion.register(F, "world", legacyconnector.v1_7_10.net.minecraft.world.World.class, net.minecraft.world.level.Level.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.world.World) o).mcc$levelObject(),
                o -> legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap((LevelAccessor) o));
        CrossVersion.register(F, "entity", legacyconnector.v1_7_10.net.minecraft.entity.Entity.class, net.minecraft.world.entity.Entity.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.entity.Entity) o).mcc$entity,
                o -> EntityBridge.wrap((net.minecraft.world.entity.Entity) o));
        CrossVersion.register(F, "nbt", legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound.class, net.minecraft.nbt.CompoundTag.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound) o).mcc$modern(),
                o -> new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound((net.minecraft.nbt.CompoundTag) o));
        CrossVersion.register(F, "fluidstack", legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack.class, net.minecraftforge.fluids.FluidStack.class,
                o -> FluidBridge.toModern((legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack) o),
                o -> FluidBridge.fromModern((net.minecraftforge.fluids.FluidStack) o));
        CrossVersion.register(F, "tileentity", legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity.class, net.minecraft.world.level.block.entity.BlockEntity.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity) o).mcc$host,
                o -> TileEntityBridge.viewOf((net.minecraft.world.level.block.entity.BlockEntity) o));
        CrossVersion.registerStates(F, new CrossVersion.States() {
            @Override
            public int meta(Object modernState) {
                return BlockBridge.legacyMeta((BlockState) modernState);
            }

            @Override
            public Object modern(Object block, int meta) {
                return BlockBridge.toModern((legacyconnector.v1_7_10.net.minecraft.block.Block) block, meta);
            }

            @Override
            public boolean owns(net.minecraft.world.level.block.Block modern) {
                return modern instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
            }

            @Override
            public boolean owns(net.minecraft.world.item.Item modern) {
                return modern instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemHolder;
            }

            @Override
            public int damage(net.minecraft.world.item.ItemStack modern) {
                var s = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(modern);
                return s == null ? 0 : s.getItemDamage();
            }

            @Override
            public net.minecraft.world.item.ItemStack withDamage(net.minecraft.world.item.ItemStack modern, int damage) {
                var s = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(modern);
                if (s == null || s.getItem() == null) return modern;
                var out = ItemBridge.toModern(s.getItem(), modern.getCount(), damage);
                if (modern.hasTag() && modern.getTag() != null) out.setTag(modern.getTag().copy());
                return out;
            }
        });
        installMoved();
        installShared();
    }

    /** Types 1.8 moved, renamed or split; they meet their 1.12.2 successors in the modern type. */
    private static void installMoved() {
        CrossVersion.register(F, "blockpos", legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates.class, net.minecraft.core.BlockPos.class,
                o -> {
                    var c = (legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates) o;
                    return new net.minecraft.core.BlockPos(c.posX, c.posY, c.posZ);
                },
                o -> {
                    var p = (net.minecraft.core.BlockPos) o;
                    return new legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates(p.getX(), p.getY(), p.getZ());
                });
        CrossVersion.register(F, "vec3", legacyconnector.v1_7_10.net.minecraft.util.Vec3.class, net.minecraft.world.phys.Vec3.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.util.Vec3) o).mcc$modern(),
                o -> vec((net.minecraft.world.phys.Vec3) o));
        CrossVersion.register(F, "aabb", legacyconnector.v1_7_10.net.minecraft.util.AxisAlignedBB.class, net.minecraft.world.phys.AABB.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.util.AxisAlignedBB) o).mcc$modern(),
                o -> legacyconnector.v1_7_10.net.minecraft.util.AxisAlignedBB.mcc$of((net.minecraft.world.phys.AABB) o));
        CrossVersion.register(F, "facing", legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.class, net.minecraft.core.Direction.class,
                o -> ((legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection) o).mcc$modern(),
                o -> legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.mcc$of((net.minecraft.core.Direction) o));
        CrossVersion.register(F, "location", legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation.class, net.minecraft.resources.ResourceLocation.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation) o).mcc$modern(),
                o -> {
                    var r = (net.minecraft.resources.ResourceLocation) o;
                    return new legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation(r.getNamespace(), r.getPath());
                });
        CrossVersion.register(F, "potioneffect", legacyconnector.v1_7_10.net.minecraft.potion.PotionEffect.class, net.minecraft.world.effect.MobEffectInstance.class,
                o -> ((legacyconnector.v1_7_10.net.minecraft.potion.PotionEffect) o).mcc$modern(),
                o -> legacyconnector.v1_7_10.net.minecraft.potion.PotionEffect.mcc$wrap((net.minecraft.world.effect.MobEffectInstance) o));
        CrossVersion.register(F, "hit", legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition.class, net.minecraft.world.phys.HitResult.class,
                CrossVersion1710::hit, o -> hit((net.minecraft.world.phys.HitResult) o));
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) Client.install();
    }

    private static legacyconnector.v1_7_10.net.minecraft.util.Vec3 vec(net.minecraft.world.phys.Vec3 v) {
        return legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(v.x, v.y, v.z);
    }

    private static Object hit(Object o) {
        var h = (legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition) o;
        var at = h.hitVec == null ? net.minecraft.world.phys.Vec3.ZERO : h.hitVec.mcc$modern();
        if (h.typeOfHit == legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition.MovingObjectType.ENTITY && h.entityHit != null && h.entityHit.mcc$entity != null)
            return new net.minecraft.world.phys.EntityHitResult(h.entityHit.mcc$entity, at);
        var side = h.sideHit < 0 || h.sideHit > 5 ? net.minecraft.core.Direction.UP : net.minecraft.core.Direction.from3DDataValue(h.sideHit);
        var pos = new net.minecraft.core.BlockPos(h.blockX, h.blockY, h.blockZ);
        return h.typeOfHit == legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition.MovingObjectType.BLOCK
                ? new net.minecraft.world.phys.BlockHitResult(at, side, pos, false) : net.minecraft.world.phys.BlockHitResult.miss(at, side, pos);
    }

    private static Object hit(net.minecraft.world.phys.HitResult hit) {
        if (hit instanceof net.minecraft.world.phys.EntityHitResult e)
            return new legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition(EntityBridge.wrap(e.getEntity()), vec(e.getLocation()));
        if (hit instanceof net.minecraft.world.phys.BlockHitResult b) {
            var p = b.getBlockPos();
            return new legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition(p.getX(), p.getY(), p.getZ(), b.getDirection().get3DDataValue(), vec(b.getLocation()),
                    b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK);
        }
        return null;
    }

    /** Icons exist only where there is an atlas. */
    private static final class Client {
        static void install() {
            CrossVersion.register(F, "sprite", legacyconnector.v1_7_10.net.minecraft.util.IIcon.class, net.minecraft.client.renderer.texture.TextureAtlasSprite.class,
                    o -> {
                        String name = ((legacyconnector.v1_7_10.net.minecraft.util.IIcon) o).mcc$modernName();
                        var id = name == null ? null : net.minecraft.resources.ResourceLocation.tryParse(name);
                        return id == null ? null : net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS).apply(id);
                    },
                    o -> legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureAtlasSprite.makeAtlasSprite(
                            ((net.minecraft.client.renderer.texture.TextureAtlasSprite) o).contents().name().toString()));
        }
    }

    // ---- shared ore dictionary (CrossOreDict) and inter-mod messages (CrossImc) ----

    private static void installShared() {
        CrossOreDict.register(F, () -> dev.modding.legacyconnector.core.LegacyMods.hasFamily(F), legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary::mcc$registrations, o -> {
            var s = (legacyconnector.v1_7_10.net.minecraft.item.ItemStack) o;
            if (s.getItem() == null) return null;
            boolean wildcard = s.getItemDamage() == WILDCARD;
            return new CrossOreDict.Entry(ItemBridge.toModern(s.getItem(), 1, wildcard ? 0 : s.getItemDamage()), wildcard);
        });
        CrossImc.register(F, legacyconnector.v1_7_10.cpw.mods.fml.common.event.FMLInterModComms::mcc$receive);
    }

    private static final int WILDCARD = legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE;

    /** Adds what other versions registered under {@code name} to a 1.7.10 lookup result (as 1.7.10 stacks, none twice). */
    public static void addForeignOres(String name, java.util.List<legacyconnector.v1_7_10.net.minecraft.item.ItemStack> out) {
        if (name == null || !CrossOreDict.shared(F)) return;
        var entries = CrossOreDict.foreign(F, name);
        if (entries.isEmpty()) return;
        java.util.Set<Object> have = new java.util.HashSet<>();
        for (var s : out) if (s != null && s.getItem() != null) have.add(java.util.List.of(s.getItem(), s.getItemDamage()));
        for (var e : entries) {
            var s = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(e.stack().copy());
            if (s == null || s.getItem() == null) continue;
            if (e.wildcard()) s.setItemDamage(WILDCARD);
            if (have.add(java.util.List.of(s.getItem(), s.getItemDamage()))) out.add(s);
        }
    }

    /** The names other versions registered the item of a 1.7.10 stack under. */
    public static java.util.Set<String> foreignOreNames(legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack) {
        if (stack == null || stack.getItem() == null || !CrossOreDict.shared(F)) return java.util.Set.of();
        int damage = stack.getItemDamage();
        var modern = ItemBridge.toModern(stack.getItem(), 1, damage == WILDCARD ? 0 : damage);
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
